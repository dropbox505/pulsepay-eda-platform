package com.pulsepay.user.service;

import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.exception.EmailDeliveryException;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateEngineException;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.time.Year;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class PasswordResetEmailDeliveryService {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;

    @Value("${spring.mail.from}")
    private String fromAddress;

    @Value("${app.password-reset.base-url}")
    private String frontendBaseUrl;

    public void sendResetLink(String email, String customerName, String token, int validMinutes) {
        try {
            String baseUrl = frontendBaseUrl.replaceAll("/+$", "");
            String resetUrl = UriComponentsBuilder.fromUriString(baseUrl)
                    .path("/reset-password")
                    .queryParam("token", token)
                    .build()
                    .encode()
                    .toUriString();

            Context context = new Context(Locale.ROOT);
            context.setVariable("customerName", customerName);
            context.setVariable("resetUrl", resetUrl);
            context.setVariable("expiryMinutes", validMinutes);
            context.setVariable("year", Year.now().getValue());
            String html = templateEngine.process("email/password-reset", context);

            var message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(email);
            helper.setSubject(ApiMessages.PASSWORD_RESET_EMAIL_SUBJECT);
            helper.setText(html, true);
            mailSender.send(message);
        } catch (MessagingException | MailException | TemplateEngineException ex) {
            throw new EmailDeliveryException(ApiMessages.EMAIL_TEMPORARILY_UNAVAILABLE, ex);
        }
    }
}
