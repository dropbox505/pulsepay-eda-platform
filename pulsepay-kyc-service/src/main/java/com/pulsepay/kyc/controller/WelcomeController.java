package com.pulsepay.kyc.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST controller exposing the health-check welcome endpoint for the KYC Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/kyc")
public class WelcomeController {

    /** Returns a simple service-alive response confirming the KYC Service is running. */
    @GetMapping("/welcome")
    public ResponseEntity<Map<String, String>> welcome() {
        return ResponseEntity.ok(Map.of(
            "message", "KYC Service is Running",
            "service", "pulsepay-kyc-service",
            "status", "UP"
        ));
    }
}
