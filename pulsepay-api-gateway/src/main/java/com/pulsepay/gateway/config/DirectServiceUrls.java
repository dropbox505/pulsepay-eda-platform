package com.pulsepay.gateway.config;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class DirectServiceUrls {

    private static final Map<String, String> PROPERTY_KEYS = Map.of(
            "pulsepay-account-service", "pulsepay.services.account.url",
            "pulsepay-kyc-service", "pulsepay.services.kyc.url",
            "pulsepay-transaction-service", "pulsepay.services.transaction.url",
            "pulsepay-fraud-service", "pulsepay.services.fraud.url",
            "pulsepay-notification-service", "pulsepay.services.notification.url",
            "pulsepay-audit-service", "pulsepay.services.audit.url",
            "pulsepay-analytics-service", "pulsepay.services.analytics.url",
            "pulsepay-user-service", "pulsepay.services.user.url"
    );

    private static final Map<String, String> DEFAULT_URLS = Map.of(
            "pulsepay-account-service", "http://localhost:8081",
            "pulsepay-kyc-service", "http://localhost:8082",
            "pulsepay-transaction-service", "http://localhost:8087",
            "pulsepay-fraud-service", "http://localhost:8084",
            "pulsepay-notification-service", "http://localhost:8083",
            "pulsepay-audit-service", "http://localhost:8085",
            "pulsepay-analytics-service", "http://localhost:8086",
            "pulsepay-user-service", "http://localhost:8088"
    );

    private final Environment environment;

    public DirectServiceUrls(Environment environment) {
        this.environment = environment;
    }

    public String baseUrl(String serviceId) {
        String propertyKey = PROPERTY_KEYS.get(serviceId);
        String defaultUrl = DEFAULT_URLS.get(serviceId);
        if (propertyKey == null || defaultUrl == null) {
            throw new IllegalArgumentException("Unknown downstream service: " + serviceId);
        }
        return environment.getProperty(propertyKey, defaultUrl);
    }
}
