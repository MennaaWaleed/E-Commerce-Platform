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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;

/**
 * Core authentication, registration, and email verification workflows.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final AppVerificationProperties verificationProperties;
    private final ApplicationEventPublisher eventPublisher;

    public AuthService(UserRepository userRepository,
                       EmailVerificationTokenRepository tokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenService jwtTokenService,
                       AppVerificationProperties verificationProperties,
                       ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.verificationProperties = verificationProperties;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (StringUtils.hasText(request.role())) {
            throw new ForbiddenRoleAssignmentException();
        }

        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException();
        }

        User user = new User(
                UUID.randomUUID(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                request.phone().trim(),
                UserRole.CUSTOMER
        );
        User savedUser = userRepository.save(user);

        issueVerificationTokenAndPublish(savedUser);

        return buildAuthResponse(savedUser);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        return buildAuthResponse(user);
    }

    @Transactional
    public UserSummary verifyEmail(String rawToken) {
        if (!StringUtils.hasText(rawToken)) {
            throw new InvalidVerificationTokenException();
        }

        String tokenHash = TokenHashing.sha256Hex(rawToken.trim());
        EmailVerificationToken verificationToken = tokenRepository.findByTokenHashWithUser(tokenHash)
                .orElseThrow(InvalidVerificationTokenException::new);

        Instant now = Instant.now();
        if (verificationToken.isUsed()) {
            throw new ExpiredOrUsedVerificationTokenException("Verification token has already been used");
        }
        if (verificationToken.isExpired(now)) {
            throw new ExpiredOrUsedVerificationTokenException("Verification token has expired");
        }

        verificationToken.markUsed(now);
        User user = verificationToken.getUser();
        if (!user.isEmailVerified()) {
            user.markEmailVerified(now);
        }

        tokenRepository.save(verificationToken);
        User savedUser = userRepository.save(user);
        return UserSummary.from(savedUser);
    }

    @Transactional
    public void resendVerification(ResendVerificationRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        userRepository.findByEmailIgnoreCase(normalizedEmail).ifPresent(user -> {
            if (!user.isEmailVerified()) {
                tokenRepository.invalidateUnusedTokensForUser(user.getId(), Instant.now());
                issueVerificationTokenAndPublish(user);
            }
        });
    }

    private void issueVerificationTokenAndPublish(User user) {
        String rawToken = TokenHashing.generateRawToken();
        String tokenHash = TokenHashing.sha256Hex(rawToken);
        Instant now = Instant.now();
        Instant expiresAt = now.plus(verificationProperties.tokenTtlMinutes(), ChronoUnit.MINUTES);

        EmailVerificationToken tokenEntity = new EmailVerificationToken(
                UUID.randomUUID(),
                user,
                tokenHash,
                expiresAt
        );
        tokenRepository.save(tokenEntity);

        String verificationUrl = UriComponentsBuilder.fromUriString(verificationProperties.baseUrl())
                .queryParam("token", rawToken)
                .toUriString();

        eventPublisher.publishEvent(new EmailVerificationRequestedEvent(
                UUID.randomUUID(),
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                rawToken,
                verificationUrl,
                expiresAt,
                now
        ));
    }

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtTokenService.generateToken(user);
        return new AuthResponse(
                accessToken,
                "Bearer",
                jwtTokenService.getExpiresInSeconds(),
                UserSummary.from(user)
        );
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
