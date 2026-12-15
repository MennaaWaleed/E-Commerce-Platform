package com.ecommerce.order.controller;

import com.ecommerce.order.config.AppIdempotencyProperties;
import com.ecommerce.order.config.AppInventoryProperties;
import com.ecommerce.order.config.AppJwtProperties;
import com.ecommerce.order.config.AppProductProperties;
import com.ecommerce.order.config.AppRabbitProperties;
import com.ecommerce.order.config.SecurityConfig;
import com.ecommerce.order.domain.OrderStatus;
import com.ecommerce.order.domain.ShippingAddress;
import com.ecommerce.order.dto.CartResponse;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.exception.ForbiddenException;
import com.ecommerce.order.exception.GlobalExceptionHandler;
import com.ecommerce.order.service.CartService;
import com.ecommerce.order.service.CheckoutService;
import com.ecommerce.order.service.OrderService;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {CartController.class, OrderController.class, AdminOrderController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties({
        AppJwtProperties.class,
        AppProductProperties.class,
        AppInventoryProperties.class,
        AppRabbitProperties.class,
        AppIdempotencyProperties.class
})
class OrderAndCartControllerTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private CheckoutService checkoutService;

    @MockitoBean
    private OrderService orderService;

    @DynamicPropertySource
    static void registerJwtProperties(DynamicPropertyRegistry registry) {
        String publicKeyPem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
        registry.add("app.jwt.public-key-pem", () -> publicKeyPem);
    }

    @Test
    void unauthenticatedRequestsReturn401AndCustomerCanManageCartButNotAdminRoutes() throws Exception {
        mockMvc.perform(get("/api/v1/cart"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        UUID userId = UUID.randomUUID();
        String customerJwt = signToken(userId, "CUSTOMER", false);

        when(cartService.getCart(userId)).thenReturn(
                new CartResponse(UUID.randomUUID(), userId, List.of(), 0, new BigDecimal("0.00"), "EGP")
        );

        mockMvc.perform(get("/api/v1/cart").header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("EGP"));

        mockMvc.perform(get("/api/v1/admin/orders").header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void checkoutBlocksUnverifiedUserAndAllowsVerifiedCustomerAndAdminCanUpdateOrderStatus() throws Exception {
        UUID userId = UUID.randomUUID();
        String unverifiedJwt = signToken(userId, "CUSTOMER", false);
        when(checkoutService.checkout(any(), eq("k-unverified"), any()))
                .thenThrow(new ForbiddenException("EMAIL_NOT_VERIFIED", "Email must be verified before checkout"));

        String checkoutBody = """
                {
                  "shippingAddress": {
                    "fullName": "Sara Ali",
                    "phone": "01012345678",
                    "street": "10 Nile St",
                    "city": "Cairo"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/orders/checkout")
                        .header("Authorization", "Bearer " + unverifiedJwt)
                        .header("Idempotency-Key", "k-unverified")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkoutBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        String verifiedJwt = signToken(userId, "CUSTOMER", true);
        UUID orderId = UUID.randomUUID();
        OrderResponse orderResponse = new OrderResponse(
                orderId, "ORD-20261215-00112233", userId, OrderStatus.CONFIRMED,
                new BigDecimal("500.00"), "EGP",
                new ShippingAddress("Sara Ali", "01012345678", "10 Nile St", "Cairo", null, null),
                null, List.of(), Instant.now(), Instant.now()
        );
        when(checkoutService.checkout(any(), eq("k-ok"), any()))
                .thenReturn(new CheckoutService.CheckoutResult(201, orderResponse, false));

        mockMvc.perform(post("/api/v1/orders/checkout")
                        .header("Authorization", "Bearer " + verifiedJwt)
                        .header("Idempotency-Key", "k-ok")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkoutBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        String adminJwt = signToken(UUID.randomUUID(), "ADMIN", true);
        when(orderService.updateAdminOrderStatus(eq(orderId), any()))
                .thenReturn(new OrderResponse(
                        orderId, "ORD-20261215-00112233", userId, OrderStatus.PROCESSING,
                        new BigDecimal("500.00"), "EGP", orderResponse.shippingAddress(),
                        null, List.of(), Instant.now(), Instant.now()
                ));

        mockMvc.perform(patch("/api/v1/admin/orders/{id}/status", orderId)
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PROCESSING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"));

        mockMvc.perform(get("/api/v1/cart").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/orders/checkout")
                        .header("Authorization", "Bearer " + adminJwt)
                        .header("Idempotency-Key", "k-admin-denied")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkoutBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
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

    private static String signToken(UUID userId, String role, boolean emailVerified) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .claim("email", "user@example.com")
                .claim("role", role)
                .claim("emailVerified", emailVerified)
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
