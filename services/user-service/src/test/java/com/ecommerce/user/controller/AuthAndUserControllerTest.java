package com.ecommerce.user.controller;

import com.ecommerce.user.config.AppJwtProperties;
import com.ecommerce.user.config.AppRabbitProperties;
import com.ecommerce.user.config.AppVerificationProperties;
import com.ecommerce.user.config.JwtConfig;
import com.ecommerce.user.config.SecurityConfig;
import com.ecommerce.user.domain.User;
import com.ecommerce.user.domain.UserRole;
import com.ecommerce.user.dto.AuthResponse;
import com.ecommerce.user.dto.UserSummary;
import com.ecommerce.user.exception.DuplicateEmailException;
import com.ecommerce.user.exception.ExpiredOrUsedVerificationTokenException;
import com.ecommerce.user.exception.GlobalExceptionHandler;
import com.ecommerce.user.service.AuthService;
import com.ecommerce.user.service.JwtTokenService;
import com.ecommerce.user.service.UserProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AuthController.class, UserController.class, JwksController.class})
@Import({SecurityConfig.class, JwtConfig.class, JwtTokenService.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties({AppJwtProperties.class, AppVerificationProperties.class, AppRabbitProperties.class})
@TestPropertySource(properties = {
        "app.jwt.issuer=ecommerce-platform-user-service",
        "app.jwt.access-token-ttl-minutes=60",
        "app.jwt.key-id=test-rs256",
        "app.jwt.allow-ephemeral=true"
})
class AuthAndUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserProfileService userProfileService;

    @Test
    void registerReturns201AndDuplicateReturns409() throws Exception {
        UUID userId = UUID.randomUUID();
        UserSummary summary = new UserSummary(userId, "new@example.com", "New User", UserRole.CUSTOMER, false, Instant.now());
        when(authService.register(any())).thenReturn(new AuthResponse("jwt", "Bearer", 3600L, summary));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"new@example.com","password":"Password123!","fullName":"New User","phone":"01012345678"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").value("jwt"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.emailVerified").value(false));

        when(authService.register(any())).thenThrow(new DuplicateEmailException());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"new@example.com","password":"Password123!","fullName":"New User","phone":"01012345678"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"weak@example.com","password":"password","fullName":"Weak User","phone":"12"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void verifyEmailReturns410WhenExpiredOrUsed() throws Exception {
        when(authService.verifyEmail("used-token"))
                .thenThrow(new ExpiredOrUsedVerificationTokenException("Verification token has already been used"));

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"used-token\"}"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("VERIFICATION_TOKEN_EXPIRED_OR_USED"));
    }

    @Test
    void usersMeRequiresValidJwtAndJwksIsPublic() throws Exception {
        mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kid").value("test-rs256"));

        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        UUID userId = UUID.randomUUID();
        User user = new User(userId, "me@example.com", "hash", "Me User", UserRole.CUSTOMER);
        String jwt = jwtTokenService.generateToken(user);
        when(userProfileService.getCurrentUser(userId))
                .thenReturn(new UserSummary(userId, "me@example.com", "Me User", UserRole.CUSTOMER, false, Instant.now()));

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("me@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void loginRejectsBadCredentialsAndVerifyEmailGetSucceeds() throws Exception {
        when(authService.login(any())).thenThrow(new com.ecommerce.user.exception.InvalidCredentialsException());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"me@example.com\",\"password\":\"wrongpass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        UUID userId = UUID.randomUUID();
        when(authService.verifyEmail("valid-token"))
                .thenReturn(new UserSummary(userId, "me@example.com", "Me User", UserRole.CUSTOMER, true, Instant.now()));

        mockMvc.perform(get("/api/v1/auth/verify-email").param("token", "valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(true));
    }
}
