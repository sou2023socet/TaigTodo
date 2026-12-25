package com.example.todolist.service;

import jakarta.mail.Session;
import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailDeliveryServiceTest {

    @Test
    void sendHtmlBuildsMultipartAlternativeMessage() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);
        EmailDeliveryService service = new EmailDeliveryService(mailSender, "sender@example.com");

        service.sendHtml("recipient@example.com", "subject", "text", "<p>text</p>");

        verify(mailSender).send(message);
        assertEquals("sender@example.com", message.getFrom()[0].toString());
        assertTrue(message.getContent() instanceof Multipart);
    }

    @Test
    void sendHtmlPropagatesFailureAfterAllAttempts() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        MailSendException failure = new MailSendException("SMTP unavailable");
        when(mailSender.createMimeMessage()).thenReturn(message);
        doThrow(failure).when(mailSender).send(any(MimeMessage.class));
        EmailDeliveryService service = new EmailDeliveryService(mailSender, "sender@example.com");

        MailSendException actual = assertThrows(
                MailSendException.class,
                () -> service.sendHtml("recipient@example.com", "subject", "text", "<p>text</p>"));

        assertSame(failure, actual);
        verify(mailSender, times(3)).send(message);
    }
}
