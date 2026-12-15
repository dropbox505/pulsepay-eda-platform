package com.pulsepay.audit.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO conveying the result of a SHA-256 integrity verification check on an audit log record.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrityVerificationResponse {

    private String auditId;
    private boolean valid;
    private String message;
    private LocalDateTime checkedAt;
}
