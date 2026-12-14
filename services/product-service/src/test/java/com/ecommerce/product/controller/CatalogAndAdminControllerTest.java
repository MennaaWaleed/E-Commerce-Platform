package com.ecommerce.product.controller;

import com.ecommerce.product.client.InventoryAvailabilityStatus;
import com.ecommerce.product.config.AppInventoryProperties;
import com.ecommerce.product.config.AppJwtProperties;
import com.ecommerce.product.config.SecurityConfig;
import com.ecommerce.product.dto.BulkProductItemResponse;
import com.ecommerce.product.dto.CategoryResponse;
import com.ecommerce.product.dto.PagedResponse;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.exception.GlobalExceptionHandler;
import com.ecommerce.product.exception.ResourceNotFoundException;
import com.ecommerce.product.exception.UnprocessableEntityException;
import com.ecommerce.product.service.AdminCatalogService;
import com.ecommerce.product.service.CatalogService;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {CatalogController.class, AdminCatalogController.class, InternalProductController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties({AppJwtProperties.class, AppInventoryProperties.class})
class CatalogAndAdminControllerTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogService catalogService;

    @MockitoBean
    private AdminCatalogService adminCatalogService;

    @DynamicPropertySource
    static void registerJwtProperties(DynamicPropertyRegistry registry) {
        String publicKeyPem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
        registry.add("app.jwt.public-key-pem", () -> publicKeyPem);
    }

    @Test
    void publicCatalogEndpointsAllowAnonymousAccessAndReturn404ForMissingProduct() throws Exception {
        UUID categoryId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        when(catalogService.listActiveCategories()).thenReturn(List.of(
                new CategoryResponse(categoryId, "Laptops", "laptops", "Workstations", true, Instant.now(), Instant.now())
        ));
        when(catalogService.searchActiveProducts(any(), any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PagedResponse<>(List.of(
                        new ProductResponse(
                                productId, categoryId, "Laptops", "LAP-1", "ProBook", "probook",
                                "16GB RAM", new BigDecimal("25000.00"), "EGP", null, true,
                                3, true, InventoryAvailabilityStatus.IN_STOCK, Instant.now(), Instant.now()
                        )
                ), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("laptops"));

        mockMvc.perform(get("/api/v1/products").param("q", "probook"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].sku").value("LAP-1"))
                .andExpect(jsonPath("$.items[0].availabilityStatus").value("IN_STOCK"));

        UUID missingId = UUID.randomUUID();
        when(catalogService.getActiveProduct(missingId))
                .thenThrow(new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product not found"));

        mockMvc.perform(get("/api/v1/products/{id}", missingId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
    }

    @Test
    void internalBulkLookupIsPermittedWithoutUserJwt() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        when(catalogService.getProductsBulk(List.of(productId))).thenReturn(List.of(
                new BulkProductItemResponse(productId, categoryId, "SKU-1", "Mouse", new BigDecimal("450.00"), "EGP", true)
        ));

        mockMvc.perform(post("/internal/products/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productIds\":[\"" + productId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].priceAmount").value(450.00))
                .andExpect(jsonPath("$.items[0].active").value(true));
    }

    @Test
    void adminEndpointsRejectAnonymousWith401AndCustomerWith403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        String customerJwt = signToken("CUSTOMER");
        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Books\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void adminCanCreateCategoryProductArchiveAndReceives422OnNegativePrice() throws Exception {
        String adminJwt = signToken("ADMIN");
        UUID categoryId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        when(adminCatalogService.createCategory(any())).thenReturn(
                new CategoryResponse(categoryId, "Keyboards", "keyboards", null, true, Instant.now(), Instant.now())
        );

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Keyboards\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("keyboards"));

        when(adminCatalogService.createProduct(any()))
                .thenThrow(new UnprocessableEntityException("INVALID_PRICE", "Product price must be greater than or equal to 0"));

        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"KB-1","name":"Mechanical KB","priceAmount":-50}
                                """.formatted(categoryId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_PRICE"));

        when(adminCatalogService.updateProductStatus(eq(productId), eq(false))).thenReturn(
                new ProductResponse(
                        productId, categoryId, "Keyboards", "KB-1", "Mechanical KB", "mechanical-kb",
                        null, new BigDecimal("1200.00"), "EGP", null, false,
                        null, null, InventoryAvailabilityStatus.UNKNOWN, Instant.now(), Instant.now()
                )
        );

        mockMvc.perform(patch("/api/v1/admin/products/{id}/status", productId)
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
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
