package com.pulsepay.account.infrastructure.adapter.in.rest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST controller providing a public health-check welcome endpoint for the account service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/accounts")
public class WelcomeController {

    /** Returns a simple service-alive response indicating the account service is running. */
    @GetMapping("/welcome")
    public ResponseEntity<Map<String, String>> welcome() {
        return ResponseEntity.ok(Map.of(
            "message", "Account Service is Running",
            "service", "pulsepay-account-service",
            "status", "UP"
        ));
    }
}
