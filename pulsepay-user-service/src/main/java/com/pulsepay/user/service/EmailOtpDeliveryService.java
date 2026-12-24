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
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateEngineException;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.time.Year;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class EmailOtpDeliveryService {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;

    @Value("${spring.mail.from}")
    private String fromAddress;

    public void sendOtp(String email, String customerName, String otp, int validMinutes) {
        try {
            Context context = new Context(Locale.ROOT);
            context.setVariable("customerName", customerName);
            context.setVariable("otp", otp);
            context.setVariable("expiryMinutes", validMinutes);
            context.setVariable("year", Year.now().getValue());
            String html = templateEngine.process("email/email-verification-otp", context);
            var message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(email);
            helper.setSubject(ApiMessages.EMAIL_OTP_TEMPLATE_SUBJECT);
            helper.setText(html, true);
            mailSender.send(message);
        } catch (MessagingException | MailException | TemplateEngineException ex) {
            throw new EmailDeliveryException(ApiMessages.EMAIL_OTP_DELIVERY_FAILED, ex);
        }
    }
}
