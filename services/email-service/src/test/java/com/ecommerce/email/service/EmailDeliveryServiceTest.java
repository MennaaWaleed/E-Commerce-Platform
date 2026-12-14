package com.ecommerce.email.service;

import com.ecommerce.email.config.AppMailProperties;
import com.ecommerce.email.domain.EmailDeliveryLog;
import com.ecommerce.email.domain.EmailDeliveryStatus;
import com.ecommerce.email.repository.EmailDeliveryLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailDeliveryServiceTest {

    @Mock
    private EmailDeliveryLogRepository logRepository;

    @Mock
    private JavaMailSender mailSender;

    private EmailDeliveryService deliveryService;

    @BeforeEach
    void setUp() {
        deliveryService = new EmailDeliveryService(
                logRepository,
                mailSender,
                new AppMailProperties("no-reply@ecommerce.local")
        );
    }

    @Test
    void deliversEmailAndRecordsSentStatus() {
        UUID eventId = UUID.randomUUID();
        RenderedEmail email = new RenderedEmail(
                eventId,
                "user.email.verification.requested",
                "alice@example.com",
                "Verify email",
                "Hello Alice"
        );
        when(logRepository.existsByEventIdAndStatus(eventId, EmailDeliveryStatus.SENT)).thenReturn(false);
        when(logRepository.findById(eventId)).thenReturn(Optional.empty());

        deliveryService.deliver(email);

        verify(mailSender).send(any(SimpleMailMessage.class));
        ArgumentCaptor<EmailDeliveryLog> captor = ArgumentCaptor.forClass(EmailDeliveryLog.class);
        verify(logRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(EmailDeliveryStatus.SENT);
        assertThat(captor.getValue().getSentAt()).isNotNull();
    }

    @Test
    void skipsDuplicateWhenAlreadySent() {
        UUID eventId = UUID.randomUUID();
        RenderedEmail email = new RenderedEmail(
                eventId,
                "user.email.verification.requested",
                "alice@example.com",
                "Verify email",
                "Hello Alice"
        );
        when(logRepository.existsByEventIdAndStatus(eventId, EmailDeliveryStatus.SENT)).thenReturn(true);

        deliveryService.deliver(email);

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        verify(logRepository, never()).save(any());
    }

    @Test
    void recordsFailedAndRethrowsOnSmtpError() {
        UUID eventId = UUID.randomUUID();
        RenderedEmail email = new RenderedEmail(
                eventId,
                "user.email.verification.requested",
                "alice@example.com",
                "Verify email",
                "Hello Alice"
        );
        when(logRepository.existsByEventIdAndStatus(eventId, EmailDeliveryStatus.SENT)).thenReturn(false);
        when(logRepository.findById(eventId)).thenReturn(Optional.empty());
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> deliveryService.deliver(email))
                .isInstanceOf(MailSendException.class);

        ArgumentCaptor<EmailDeliveryLog> captor = ArgumentCaptor.forClass(EmailDeliveryLog.class);
        verify(logRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(EmailDeliveryStatus.FAILED);
        assertThat(captor.getValue().getErrorMessage()).contains("SMTP down");
    }
}
