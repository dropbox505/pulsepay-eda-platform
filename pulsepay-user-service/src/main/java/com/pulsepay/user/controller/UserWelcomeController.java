package com.pulsepay.user.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;

/**
 * REST controller providing a public health-check endpoint for the User Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/user")
public class UserWelcomeController {

    /** Returns service status information without requiring authentication. */
    @GetMapping("/welcome")
    @Operation(summary = "Health check", description = "Returns service status — no authentication required")
    public ResponseEntity<Map<String, String>> welcome() {
        return ResponseEntity.ok(Map.of(
            "message", "User Service is Running",
            "service", "pulsepay-user-service",
            "status", "UP"
        ));
    }
}
