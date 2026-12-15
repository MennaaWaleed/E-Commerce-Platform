package com.ecommerce.user.service;

import com.ecommerce.user.config.AppVerificationProperties;
import com.ecommerce.user.domain.EmailVerificationToken;
import com.ecommerce.user.domain.User;
import com.ecommerce.user.domain.UserRole;
import com.ecommerce.user.dto.AuthResponse;
import com.ecommerce.user.dto.LoginRequest;
import com.ecommerce.user.dto.RegisterRequest;
import com.ecommerce.user.dto.ResendVerificationRequest;
import com.ecommerce.user.dto.UserSummary;
import com.ecommerce.user.event.EmailVerificationRequestedEvent;
import com.ecommerce.user.exception.DuplicateEmailException;
import com.ecommerce.user.exception.ExpiredOrUsedVerificationTokenException;
import com.ecommerce.user.exception.ForbiddenRoleAssignmentException;
import com.ecommerce.user.exception.InvalidCredentialsException;
import com.ecommerce.user.exception.InvalidVerificationTokenException;
import com.ecommerce.user.repository.EmailVerificationTokenRepository;
import com.ecommerce.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailVerificationTokenRepository tokenRepository;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        AppVerificationProperties verificationProperties = new AppVerificationProperties(
                1440,
                "http://localhost:8080/api/v1/auth/verify-email"
        );
        authService = new AuthService(
                userRepository,
                tokenRepository,
                passwordEncoder,
                jwtTokenService,
                verificationProperties,
                eventPublisher
        );
    }

    @Test
    void registerCreatesUnverifiedCustomerHashesTokenAndPublishesEvent() {
        when(userRepository.existsByEmailIgnoreCase("user@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tokenRepository.save(any(EmailVerificationToken.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtTokenService.generateToken(any(User.class))).thenReturn("signed-jwt");
        when(jwtTokenService.getExpiresInSeconds()).thenReturn(3600L);

        AuthResponse response = authService.register(new RegisterRequest(
                "  USER@Example.com ",
                "StrongPass123!",
                "  Test User ",
                " +20 101 234 5678 ",
                null
        ));

        assertThat(response.accessToken()).isEqualTo("signed-jwt");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.user().email()).isEqualTo("user@example.com");
        assertThat(response.user().fullName()).isEqualTo("Test User");
        assertThat(response.user().phone()).isEqualTo("+20 101 234 5678");
        assertThat(response.user().role()).isEqualTo(UserRole.CUSTOMER);
        assertThat(response.user().emailVerified()).isFalse();

        ArgumentCaptor<EmailVerificationToken> tokenCaptor = ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());

        ArgumentCaptor<EmailVerificationRequestedEvent> eventCaptor =
                ArgumentCaptor.forClass(EmailVerificationRequestedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());

        EmailVerificationRequestedEvent published = eventCaptor.getValue();
        assertThat(published.email()).isEqualTo("user@example.com");
        assertThat(published.verificationToken()).isNotBlank();
        assertThat(published.verificationUrl()).contains("token=" + published.verificationToken());
        assertThat(tokenCaptor.getValue().getTokenHash())
                .isEqualTo(TokenHashing.sha256Hex(published.verificationToken()));
    }

    @Test
    void registerRejectsClientSuppliedRole() {
        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                "user@example.com",
                "StrongPass123!",
                "Test User",
                "01012345678",
                "ADMIN"
        ))).isInstanceOf(ForbiddenRoleAssignmentException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("user@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                "User@example.com",
                "StrongPass123!",
                "Test User",
                "01012345678",
                null
        ))).isInstanceOf(DuplicateEmailException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void loginAllowsUnverifiedUserAndRejectsWrongPassword() {
        User user = new User(
                UUID.randomUUID(),
                "user@example.com",
                passwordEncoder.encode("StrongPass123!"),
                "Test User",
                UserRole.CUSTOMER
        );
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(jwtTokenService.generateToken(user)).thenReturn("signed-jwt");
        when(jwtTokenService.getExpiresInSeconds()).thenReturn(3600L);

        AuthResponse response = authService.login(new LoginRequest("USER@example.com", "StrongPass123!"));
        assertThat(response.accessToken()).isEqualTo("signed-jwt");
        assertThat(response.user().emailVerified()).isFalse();

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@example.com", "WrongPass!")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void verifyEmailMarksUserVerifiedAndRejectsReplayOrExpired() {
        User user = new User(UUID.randomUUID(), "user@example.com", "hash", "Test User", UserRole.CUSTOMER);
        String rawToken = "sample-raw-token";
        String tokenHash = TokenHashing.sha256Hex(rawToken);
        EmailVerificationToken token = new EmailVerificationToken(
                UUID.randomUUID(),
                user,
                tokenHash,
                Instant.now().plus(30, ChronoUnit.MINUTES)
        );

        when(tokenRepository.findByTokenHashWithUser(tokenHash)).thenReturn(Optional.of(token));
        when(userRepository.save(user)).thenReturn(user);

        UserSummary verified = authService.verifyEmail(rawToken);
        assertThat(verified.emailVerified()).isTrue();
        assertThat(token.isUsed()).isTrue();

        assertThatThrownBy(() -> authService.verifyEmail(rawToken))
                .isInstanceOf(ExpiredOrUsedVerificationTokenException.class);

        EmailVerificationToken expired = new EmailVerificationToken(
                UUID.randomUUID(),
                user,
                TokenHashing.sha256Hex("expired-token"),
                Instant.now().minus(1, ChronoUnit.MINUTES)
        );
        when(tokenRepository.findByTokenHashWithUser(TokenHashing.sha256Hex("expired-token")))
                .thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.verifyEmail("expired-token"))
                .isInstanceOf(ExpiredOrUsedVerificationTokenException.class);

        when(tokenRepository.findByTokenHashWithUser(TokenHashing.sha256Hex("missing")))
                .thenReturn(Optional.empty());
        assertThatThrownBy(() -> authService.verifyEmail("missing"))
                .isInstanceOf(InvalidVerificationTokenException.class);
    }

    @Test
    void resendVerificationInvalidatesPreviousTokensAndPublishesNewEvent() {
        User user = new User(UUID.randomUUID(), "user@example.com", "hash", "Test User", UserRole.CUSTOMER);
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.save(any(EmailVerificationToken.class))).thenAnswer(inv -> inv.getArgument(0));

        authService.resendVerification(new ResendVerificationRequest("user@example.com"));

        verify(tokenRepository).invalidateUnusedTokensForUser(eq(user.getId()), any(Instant.class));
        verify(eventPublisher).publishEvent(any(EmailVerificationRequestedEvent.class));
    }
}
