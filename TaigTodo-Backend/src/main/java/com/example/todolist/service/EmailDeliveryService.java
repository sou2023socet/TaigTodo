package com.example.todolist.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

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

    @Async("authenticationMailExecutor")
    public void send(String recipient, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                mailSender.send(message);
                logger.info("Authentication email delivered: subject={}, recipientMasked={}",
                        subject, maskRecipient(recipient));
                return;
            } catch (MailException ex) {
                logger.warn("Authentication email delivery attempt {} of {} failed: subject={}, recipientMasked={}",
                        attempt, MAX_ATTEMPTS, subject, maskRecipient(recipient), ex);
                if (attempt == MAX_ATTEMPTS) {
                    logger.error("Authentication email delivery exhausted retries: subject={}, recipientMasked={}",
                            subject, maskRecipient(recipient), ex);
                    return;
                }
                try {
                    Thread.sleep(250L * (1L << (attempt - 1)));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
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
