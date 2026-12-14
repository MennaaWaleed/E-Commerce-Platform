package com.ecommerce.inventory.controller;

import com.ecommerce.inventory.config.AppJwtProperties;
import com.ecommerce.inventory.config.AppRabbitProperties;
import com.ecommerce.inventory.config.SecurityConfig;
import com.ecommerce.inventory.domain.ReservationStatus;
import com.ecommerce.inventory.dto.InventoryAvailabilityItem;
import com.ecommerce.inventory.dto.ReservationItemResponse;
import com.ecommerce.inventory.dto.ReservationResponse;
import com.ecommerce.inventory.dto.StockItemResponse;
import com.ecommerce.inventory.exception.ConflictException;
import com.ecommerce.inventory.exception.GlobalExceptionHandler;
import com.ecommerce.inventory.exception.UnprocessableEntityException;
import com.ecommerce.inventory.service.AdminInventoryService;
import com.ecommerce.inventory.service.InventoryService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {InternalInventoryController.class, AdminInventoryController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties({AppJwtProperties.class, AppRabbitProperties.class})
class InventoryControllerTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService inventoryService;

    @MockitoBean
    private AdminInventoryService adminInventoryService;

    @DynamicPropertySource
    static void registerJwtProperties(DynamicPropertyRegistry registry) {
        String publicKeyPem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
        registry.add("app.jwt.public-key-pem", () -> publicKeyPem);
    }

    @Test
    void internalEndpointsHandleAvailabilityReserveAndOutOfStockConflict() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();

        when(inventoryService.getAvailability(List.of(productId)))
                .thenReturn(List.of(new InventoryAvailabilityItem(productId, 8, true)));

        mockMvc.perform(post("/internal/inventory/availability")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productIds\":[\"" + productId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].availableQty").value(8))
                .andExpect(jsonPath("$.items[0].inStock").value(true));

        when(inventoryService.reserve(any())).thenReturn(new ReservationResponse(
                UUID.randomUUID(), "res-1", orderId, ReservationStatus.DEDUCTED,
                List.of(new ReservationItemResponse(productId, 2)), Instant.now(), null
        ));

        mockMvc.perform(post("/internal/inventory/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reservationKey":"res-1","orderId":"%s","items":[{"productId":"%s","quantity":2}]}
                                """.formatted(orderId, productId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DEDUCTED"));

        when(inventoryService.reserve(any())).thenThrow(new ConflictException("OUT_OF_STOCK", "Insufficient stock"));

        mockMvc.perform(post("/internal/inventory/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reservationKey":"res-2","orderId":"%s","items":[{"productId":"%s","quantity":99}]}
                                """.formatted(orderId, productId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OUT_OF_STOCK"));
    }

    @Test
    void adminEndpointsEnforceRolesAndRejectNegativeQtyWith422() throws Exception {
        UUID productId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/admin/inventory/{id}", productId))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        String customerJwt = signToken("CUSTOMER");
        mockMvc.perform(put("/api/v1/admin/inventory/{id}", productId)
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableQty\":10}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        String adminJwt = signToken("ADMIN");
        when(adminInventoryService.setStock(eq(productId), eq(-5)))
                .thenThrow(new UnprocessableEntityException("INVALID_QUANTITY", "availableQty must be >= 0"));

        mockMvc.perform(put("/api/v1/admin/inventory/{id}", productId)
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableQty\":-5}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_QUANTITY"));

        when(adminInventoryService.setStock(eq(productId), eq(12)))
                .thenReturn(new StockItemResponse(productId, 12, true, Instant.now()));

        mockMvc.perform(put("/api/v1/admin/inventory/{id}", productId)
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableQty\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQty").value(12))
                .andExpect(jsonPath("$.inStock").value(true));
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
