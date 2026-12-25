package com.example.todolist.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;

@Service
public class EmailDeliveryService {
    private static final Logger logger = LoggerFactory.getLogger(EmailDeliveryService.class);
    private static final int MAX_ATTEMPTS = 3;

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public EmailDeliveryService(
            JavaMailSender mailSender,
            @Value("${app.mail-from}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    public void send(String recipient, String subject, String body) {
        deliver(recipient, subject, body, null);
    }

    public void sendHtml(String recipient, String subject, String plainText, String htmlBody) {
        deliver(recipient, subject, plainText, htmlBody);
    }

    private void deliver(String recipient, String subject, String plainText, String htmlBody) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, htmlBody != null, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress);
            helper.setTo(recipient);
            helper.setSubject(subject);
            if (htmlBody == null) {
                helper.setText(plainText);
            } else {
                helper.setText(plainText, htmlBody);
            }
        } catch (MessagingException ex) {
            throw new MailPreparationException("Unable to prepare authentication email", ex);
        }

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                mailSender.send(message);
                logger.info("Authentication email accepted by SMTP server: subject={}, recipientMasked={}",
                        subject, maskRecipient(recipient));
                return;
            } catch (MailException ex) {
                logger.warn("Authentication email delivery attempt {} of {} failed: subject={}, recipientMasked={}",
                        attempt, MAX_ATTEMPTS, subject, maskRecipient(recipient), ex);
                if (attempt == MAX_ATTEMPTS) {
                    logger.error("Authentication email delivery exhausted retries: subject={}, recipientMasked={}",
                            subject, maskRecipient(recipient), ex);
                    throw ex;
                }
                try {
                    Thread.sleep(250L * (1L << (attempt - 1)));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new MailSendException(
                            "Authentication email delivery retry was interrupted", interrupted);
                }
            }
        }
    }

    private String maskRecipient(String recipient) {
        int at = recipient == null ? -1 : recipient.indexOf('@');
        if (at <= 1) return "***";
        return recipient.substring(0, 1) + "***@" + recipient.substring(at + 1);
    }
}
