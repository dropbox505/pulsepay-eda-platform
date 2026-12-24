package com.pulsepay.user.controller;

import java.util.Map;

import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.constants.UserApiPaths;
import org.springframework.beans.factory.annotation.Value;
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
@RequestMapping(UserApiPaths.BASE)
public class UserWelcomeController {

    @Value("${spring.application.name}")
    private String applicationName;

    /** Returns service status information without requiring authentication. */
    @GetMapping(UserApiPaths.WELCOME)
    @Operation(summary = "Health check", description = "Returns service status — no authentication required")
    public ResponseEntity<Map<String, String>> welcome() {
        return ResponseEntity.ok(Map.of(
            "message", ApiMessages.WELCOME,
            "service", applicationName,
            "status", ApiMessages.SERVICE_STATUS_UP
        ));
    }
}
