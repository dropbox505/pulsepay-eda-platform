package com.pulsepay.audit.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO carrying the payload required to create a new audit log entry via the REST API.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLogRequest {

    @NotBlank(message = "eventType is required")
    private String eventType;

    private String aggregateType;

    @NotBlank(message = "aggregateId is required")
    private String aggregateId;

    private String action;
    private String actorId;
    private String actorType;
    private String oldValue;
    private String newValue;
    private String ipAddress;
    private String correlationId;

    @NotNull(message = "eventTimestamp is required")
    private LocalDateTime eventTimestamp;
}
