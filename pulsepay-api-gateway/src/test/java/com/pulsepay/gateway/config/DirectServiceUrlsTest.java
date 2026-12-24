package com.pulsepay.gateway.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DirectServiceUrlsTest {

    @Test
    void usesLocalUrlByDefault() {
        DirectServiceUrls serviceUrls = new DirectServiceUrls(new MockEnvironment());

        assertEquals("http://localhost:8081", serviceUrls.baseUrl("pulsepay-account-service"));
    }

    @Test
    void usesConfiguredUrlWhenPresent() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("pulsepay.services.account.url", "http://account-service:8081");
        DirectServiceUrls serviceUrls = new DirectServiceUrls(environment);

        assertEquals("http://account-service:8081", serviceUrls.baseUrl("pulsepay-account-service"));
    }
}
