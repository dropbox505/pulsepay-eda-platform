package com.pulsepay.notification.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST controller providing a health-check welcome endpoint for the Notification Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/notifications")
public class WelcomeController {

    /** Returns a simple status map confirming the Notification Service is running. */
    @GetMapping("/welcome")
    public ResponseEntity<Map<String, String>> welcome() {
        return ResponseEntity.ok(Map.of(
            "message", "Notification Service is Running",
            "service", "pulsepay-notification-service",
            "status", "UP"
        ));
    }
}
