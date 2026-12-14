package com.ecommerce.user.service;

import com.ecommerce.user.config.AppJwtProperties;
import com.ecommerce.user.config.JwtConfig;
import com.ecommerce.user.domain.User;
import com.ecommerce.user.domain.UserRole;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceTest {

    @Test
    void generatesSignedRs256JwtWithExpectedClaimsAndPublicJwks() {
        AppJwtProperties properties = new AppJwtProperties(
                "ecommerce-platform-user-service",
                60,
                "test-key-id",
                "",
                "",
                true
        );
        JwtConfig jwtConfig = new JwtConfig();
        RSAKey rsaKey = jwtConfig.rsaSigningKey(properties);
        JwtEncoder encoder = jwtConfig.jwtEncoder(rsaKey);
        JwtDecoder decoder = jwtConfig.jwtDecoder(rsaKey);
        JWKSet jwkSet = jwtConfig.publicJwkSet(rsaKey);

        JwtTokenService tokenService = new JwtTokenService(encoder, properties);
        UUID userId = UUID.randomUUID();
        User user = new User(userId, "alice@example.com", "hashed", "Alice", UserRole.CUSTOMER);

        String token = tokenService.generateToken(user);
        Jwt decoded = decoder.decode(token);

        assertThat(decoded.getSubject()).isEqualTo(userId.toString());
        assertThat(decoded.getClaimAsString("email")).isEqualTo("alice@example.com");
        assertThat(decoded.getClaimAsString("role")).isEqualTo("CUSTOMER");
        assertThat(decoded.getClaimAsBoolean("emailVerified")).isFalse();
        assertThat(decoded.getClaimAsString("iss")).isEqualTo("ecommerce-platform-user-service");
        assertThat(jwkSet.getKeys()).hasSize(1);
        assertThat(jwkSet.getKeys().get(0).isPrivate()).isFalse();
        assertThat(jwkSet.getKeys().get(0).getKeyID()).isEqualTo("test-key-id");
    }
}
