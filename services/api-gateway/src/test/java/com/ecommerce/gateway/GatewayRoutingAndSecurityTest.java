package com.ecommerce.gateway;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutingAndSecurityTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final HttpServer DOWNSTREAM = startDownstreamServer();
    private static final int CLOSED_PORT = findUnusedPort();

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .build();

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        String baseUrl = "http://localhost:" + DOWNSTREAM.getAddress().getPort();
        String publicPem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
        registry.add("USER_SERVICE_URL", () -> baseUrl);
        registry.add("PRODUCT_SERVICE_URL", () -> baseUrl);
        registry.add("ORDER_SERVICE_URL", () -> baseUrl);
        registry.add("INVENTORY_SERVICE_URL", () -> "http://localhost:" + CLOSED_PORT);
        registry.add("app.jwt.public-key-pem", () -> publicPem);
    }

    @AfterAll
    static void stopServer() {
        DOWNSTREAM.stop(0);
    }

    @Test
    void enforcesCorsJwtRolesInternalIsolationCorrelationAndUpstreamErrorJson() throws Exception {
        String baseUrl = "http://localhost:" + port;

        // 1. CORS preflight
        HttpResponse<String> preflight = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/products"))
                        .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(preflight.statusCode()).isEqualTo(200);
        assertThat(preflight.headers().firstValue("Access-Control-Allow-Origin"))
                .contains("http://localhost:5173");
        assertThat(preflight.headers().firstValue("X-Correlation-Id")).isPresent();

        // 2. Public catalog & auth routes allowed anonymously + correlation header forwarded
        HttpResponse<String> publicProducts = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/products"))
                        .header("X-Correlation-Id", "corr-test-123")
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(publicProducts.statusCode()).isEqualTo(200);
        assertThat(publicProducts.body()).contains("\"path\":\"/api/v1/products\"");
        assertThat(publicProducts.body()).contains("\"correlation\":\"corr-test-123\"");
        assertThat(publicProducts.headers().firstValue("X-Correlation-Id")).contains("corr-test-123");

        HttpResponse<String> authLogin = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/login"))
                        .POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(authLogin.statusCode()).isEqualTo(200);

        // 3. Protected route rejects anonymous with 401 JSON
        HttpResponse<String> anonCart = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/cart")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(anonCart.statusCode()).isEqualTo(401);
        assertThat(anonCart.body()).contains("\"code\":\"UNAUTHORIZED\"");

        // 4. CUSTOMER JWT accesses /api/v1/cart (200) but is rejected on /api/v1/admin/** (403)
        String customerJwt = signToken("CUSTOMER");
        HttpResponse<String> customerCart = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/cart"))
                        .header("Authorization", "Bearer " + customerJwt)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(customerCart.statusCode()).isEqualTo(200);
        assertThat(customerCart.body()).contains("\"hasAuth\":true");

        HttpResponse<String> customerAdmin = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/admin/products"))
                        .header("Authorization", "Bearer " + customerJwt)
                        .POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(customerAdmin.statusCode()).isEqualTo(403);
        assertThat(customerAdmin.body()).contains("\"code\":\"FORBIDDEN\"");

        // 5. ADMIN JWT accesses /api/v1/admin/products (200), but customer cart/orders and /internal/** are denied (403)
        String adminJwt = signToken("ADMIN");
        HttpResponse<String> adminCartDenied = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/cart"))
                        .header("Authorization", "Bearer " + adminJwt)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(adminCartDenied.statusCode()).isEqualTo(403);
        assertThat(adminCartDenied.body()).contains("\"code\":\"FORBIDDEN\"");

        HttpResponse<String> adminOrdersDenied = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/orders/checkout"))
                        .header("Authorization", "Bearer " + adminJwt)
                        .POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(adminOrdersDenied.statusCode()).isEqualTo(403);
        assertThat(adminOrdersDenied.body()).contains("\"code\":\"FORBIDDEN\"");
        HttpResponse<String> adminProducts = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/admin/products"))
                        .header("Authorization", "Bearer " + adminJwt)
                        .POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(adminProducts.statusCode()).isEqualTo(200);

        HttpResponse<String> internalBlocked = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/internal/products/bulk"))
                        .header("Authorization", "Bearer " + adminJwt)
                        .POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(internalBlocked.statusCode()).isEqualTo(403);

        // 6. Unreachable downstream returns structured 503 UPSTREAM_UNAVAILABLE JSON
        HttpResponse<String> unavailable = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/admin/inventory/11111111-1111-1111-1111-111111111111"))
                        .header("Authorization", "Bearer " + adminJwt)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(unavailable.statusCode()).isEqualTo(503);
        assertThat(unavailable.body()).contains("\"code\":\"UPSTREAM_UNAVAILABLE\"");
    }

    private static HttpServer startDownstreamServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
            server.createContext("/", exchange -> {
                String correlation = exchange.getRequestHeaders().getFirst("X-Correlation-Id");
                boolean hasAuth = exchange.getRequestHeaders().getFirst("Authorization") != null;
                byte[] json = ("{\"path\":\"" + exchange.getRequestURI().getPath()
                        + "\",\"correlation\":\"" + (correlation != null ? correlation : "")
                        + "\",\"hasAuth\":" + hasAuth + "}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, json.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(json);
                }
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static int findUnusedPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String signToken(String role) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(UUID.randomUUID().toString())
                .claim("role", role)
                .claim("emailVerified", true)
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(Instant.now().plusSeconds(3600)))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).build(),
                claims
        );
        jwt.sign(new RSASSASigner((RSAPrivateKey) KEY_PAIR.getPrivate()));
        return jwt.serialize();
    }
}
