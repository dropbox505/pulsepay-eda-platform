package com.pulsepay.notification.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.pulsepay.notification.service.EmailTemplateService;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplateServiceTest {

    private EmailTemplateService service;

    @BeforeEach
    void setUp() {
        service = new EmailTemplateService();
    }

    @Test
    void buildAccountWelcomeEmail_contains_customer_name() {
        String result = service.buildAccountWelcomeEmail("John", "ACC123");
        assertThat(result).contains("John");
    }

    @Test
    void buildAccountWelcomeEmail_contains_account_number() {
        String result = service.buildAccountWelcomeEmail("John", "ACC123");
        assertThat(result).contains("ACC123");
    }

    @Test
    void buildAccountWelcomeEmail_is_valid_html() {
        String result = service.buildAccountWelcomeEmail("John", "ACC123");
        assertThat(result.trim()).startsWith("<!DOCTYPE html>");
    }

    @Test
    void buildKycApprovedEmail_contains_customer_name() {
        String result = service.buildKycApprovedEmail("Jane");
        assertThat(result).contains("Jane");
    }

    @Test
    void buildKycApprovedEmail_is_not_blank() {
        String result = service.buildKycApprovedEmail("Jane");
        assertThat(result).isNotBlank();
    }

    @Test
    void buildKycRejectedEmail_contains_name_and_reason() {
        String result = service.buildKycRejectedEmail("Bob", "Documents expired");
        assertThat(result).contains("Bob");
        assertThat(result).contains("Documents expired");
    }

    @Test
    void buildFraudAlertEmail_contains_customer_id_and_account_id() {
        String result = service.buildFraudAlertEmail("CUST-001", "ACC-001");
        assertThat(result).contains("CUST-001");
        assertThat(result).contains("ACC-001");
    }

    @Test
    void buildGenericEmail_contains_subject_and_message() {
        String result = service.buildGenericEmail("Test Subject", "Test message body");
        assertThat(result).contains("Test Subject");
        assertThat(result).contains("Test message body");
    }

    @Test
    void buildGenericEmail_wraps_in_html() {
        String result = service.buildGenericEmail("Subject", "Message");
        assertThat(result.trim()).startsWith("<!DOCTYPE html>");
        assertThat(result).contains("</html>");
    }
}
