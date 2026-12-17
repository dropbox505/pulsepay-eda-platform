package com.pulsepay.transaction.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Simple health-check REST controller that returns service status information for the transaction service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/transactions")
public class WelcomeController {

    /** Returns a JSON map confirming the transaction service is running and healthy. */
    @GetMapping("/welcome")
    public ResponseEntity<Map<String, String>> welcome() {
        return ResponseEntity.ok(Map.of(
            "message", "Transaction Service is Running",
            "service", "pulsepay-transaction-service",
            "status", "UP"
        ));
    }
}
