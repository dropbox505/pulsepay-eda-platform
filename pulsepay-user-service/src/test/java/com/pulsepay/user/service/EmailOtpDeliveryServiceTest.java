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
class EmailOtpDeliveryServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private EmailOtpDeliveryService deliveryService;

    @BeforeEach
    void setUp() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        templateEngine.setTemplateResolver(resolver);

        deliveryService = new EmailOtpDeliveryService(mailSender, templateEngine);
        ReflectionTestUtils.setField(deliveryService, "fromAddress", "noreply@pulsepay.com");
    }

    @Test
    void sendOtp_rendersTemplateAndSendsResponsiveHtmlMessage() throws Exception {
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);

        deliveryService.sendOtp("ava@example.com", "Ava Morgan", "012345", 5);

        verify(mailSender).send(same(message));
        message.saveChanges();
        assertEquals("noreply@pulsepay.com", message.getFrom()[0].toString());
        assertEquals("ava@example.com", message.getAllRecipients()[0].toString());
        assertEquals("Verify your PulsePay email address", message.getSubject());
        assertTrue(message.getContentType().contains("text/html"));
        String html = (String) message.getContent();
        assertTrue(html.contains("Ava Morgan"));
        assertTrue(html.contains("Verify your email address"));
        assertTrue(html.contains("012345"));
        assertTrue(html.contains("Expires in <span"));
        assertTrue(html.contains(">5</span> minutes"));
        assertTrue(html.contains("never ask you for your OTP"));
        assertTrue(html.contains("automated message"));
        assertTrue(html.contains("PulsePay Security Team"));
        assertTrue(html.contains(String.valueOf(java.time.Year.now().getValue())));
        assertFalse(html.contains("${otp}"));
    }

    @Test
    void sendOtp_mailProviderFailureIsWrapped() {
        when(mailSender.createMimeMessage())
                .thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        doThrow(new MailSendException("provider unavailable"))
                .when(mailSender).send(any(MimeMessage.class));

        EmailDeliveryException error = assertThrows(EmailDeliveryException.class,
                () -> deliveryService.sendOtp("ava@example.com", "Ava Morgan", "012345", 5));

        assertEquals("Failed to send email verification OTP", error.getMessage());
    }
}
