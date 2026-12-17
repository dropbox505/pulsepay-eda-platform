package com.pulsepay.fraud.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST controller providing a public health/welcome endpoint for the Fraud Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/fraud")
public class WelcomeController {

    /** Returns a simple status message confirming the Fraud Service is running. */
    @GetMapping("/welcome")
    public ResponseEntity<Map<String, String>> welcome() {
        return ResponseEntity.ok(Map.of(
            "message", "Fraud Service is Running",
            "service", "pulsepay-fraud-service",
            "status", "UP"
        ));
    }
}
