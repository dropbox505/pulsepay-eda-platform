package com.pulsepay.analytics.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST controller that exposes a health-check welcome endpoint for the Analytics Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/analytics")
public class WelcomeController {

    /** Returns a service-alive response confirming the Analytics Service is running. */
    @GetMapping("/welcome")
    public ResponseEntity<Map<String, String>> welcome() {
        return ResponseEntity.ok(Map.of(
            "message", "Analytics Service is Running",
            "service", "pulsepay-analytics-service",
            "status", "UP"
        ));
    }
}
