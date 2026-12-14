package com.ecommerce.email.service;

import com.ecommerce.email.config.AppMailProperties;
import com.ecommerce.email.domain.EmailDeliveryLog;
import com.ecommerce.email.domain.EmailDeliveryStatus;
import com.ecommerce.email.repository.EmailDeliveryLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Sends outbound emails idempotently using email_delivery_logs keyed by eventId.
 */
@Service
public class EmailDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryService.class);
    private static final int MAX_ERROR_LENGTH = 500;

    private final EmailDeliveryLogRepository logRepository;
    private final JavaMailSender mailSender;
    private final AppMailProperties mailProperties;

    public EmailDeliveryService(EmailDeliveryLogRepository logRepository,
                                JavaMailSender mailSender,
                                AppMailProperties mailProperties) {
        this.logRepository = logRepository;
        this.mailSender = mailSender;
        this.mailProperties = mailProperties;
    }

    public void deliver(RenderedEmail email) {
        if (logRepository.existsByEventIdAndStatus(email.eventId(), EmailDeliveryStatus.SENT)) {
            log.info("Skipping duplicate email eventId={} eventType={}", email.eventId(), email.eventType());
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailProperties.fromAddress());
            message.setTo(email.recipientEmail());
            message.setSubject(email.subject());
            message.setText(email.body());
            mailSender.send(message);

            recordOutcome(email, EmailDeliveryStatus.SENT, null, Instant.now());
            log.info("Sent email eventId={} eventType={} recipient={}", email.eventId(), email.eventType(), email.recipientEmail());
        } catch (RuntimeException ex) {
            recordOutcome(email, EmailDeliveryStatus.FAILED, truncate(ex.getMessage()), null);
            log.warn("Failed to send email eventId={} eventType={}: {}", email.eventId(), email.eventType(), ex.getMessage());
            throw ex;
        }
    }

    private void recordOutcome(RenderedEmail email, EmailDeliveryStatus status, String errorMessage, Instant sentAt) {
        EmailDeliveryLog entry = logRepository.findById(email.eventId())
                .orElseGet(() -> new EmailDeliveryLog(
                        email.eventId(),
                        email.eventType(),
                        email.recipientEmail(),
                        status,
                        errorMessage,
                        sentAt
                ));
        if (status == EmailDeliveryStatus.SENT) {
            entry.markSent(sentAt);
        } else {
            entry.markFailed(errorMessage);
        }
        logRepository.save(entry);
    }

    private static String truncate(String value) {
        if (value == null) {
            return "Unknown mail delivery error";
        }
        return value.length() <= MAX_ERROR_LENGTH ? value : value.substring(0, MAX_ERROR_LENGTH);
    }
}
