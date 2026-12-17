package com.pulsepay.audit.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST controller exposing a lightweight health/welcome endpoint for the Audit Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/audit")
public class WelcomeController {

    /** Returns a JSON map confirming the service is up and running. */
    @GetMapping("/welcome")
    public ResponseEntity<Map<String, String>> welcome() {
        return ResponseEntity.ok(Map.of(
            "message", "Audit Service is Running",
            "service", "pulsepay-audit-service",
            "status", "UP"
        ));
    }
}
