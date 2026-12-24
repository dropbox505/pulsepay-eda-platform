package com.pulsepay.user.service;

import com.pulsepay.user.exception.EmailDeliveryException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetEmailDeliveryServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private PasswordResetEmailDeliveryService deliveryService;

    @BeforeEach
    void setUp() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        templateEngine.setTemplateResolver(resolver);

        deliveryService = new PasswordResetEmailDeliveryService(mailSender, templateEngine);
        ReflectionTestUtils.setField(deliveryService, "fromAddress", "noreply@pulsepay.com");
        ReflectionTestUtils.setField(deliveryService, "frontendBaseUrl", "https://pulsepay.example/");
    }

    @Test
    void sendResetLink_rendersAndSendsOneTimeResetLink() throws Exception {
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);

        deliveryService.sendResetLink("ava@example.com", "Ava Morgan", "raw-reset-token", 60);

        verify(mailSender).send(same(message));
        message.saveChanges();
        assertEquals("noreply@pulsepay.com", message.getFrom()[0].toString());
        assertEquals("ava@example.com", message.getAllRecipients()[0].toString());
        assertEquals("Reset your PulsePay password", message.getSubject());
        String html = (String) message.getContent();
        assertTrue(html.contains("Ava Morgan"));
        assertTrue(html.contains("https://pulsepay.example/reset-password?token=raw-reset-token"));
        assertTrue(html.contains("60</span> minutes"));
        assertFalse(html.contains("${resetUrl}"));
    }

    @Test
    void sendResetLink_providerFailureIsWrapped() {
        when(mailSender.createMimeMessage())
                .thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        doThrow(new MailSendException("provider unavailable"))
                .when(mailSender).send(any(MimeMessage.class));

        assertThrows(EmailDeliveryException.class,
                () -> deliveryService.sendResetLink(
                        "ava@example.com", "Ava Morgan", "raw-reset-token", 60));
    }
}
