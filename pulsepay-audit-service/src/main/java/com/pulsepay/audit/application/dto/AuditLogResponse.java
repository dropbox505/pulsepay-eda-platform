package com.pulsepay.audit.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO representing a fully populated audit log record returned to API consumers.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLogResponse {

    private UUID id;
    private String auditId;
    private String eventType;
    private String aggregateType;
    private String aggregateId;
    private String action;
    private String actorId;
    private String actorType;
    private String oldValue;
    private String newValue;
    private String ipAddress;
    private String correlationId;
    private String kafkaTopic;
    private Integer kafkaPartition;
    private Long kafkaOffset;
    private LocalDateTime eventTimestamp;
    private LocalDateTime createdAt;
    private String checksum;
    /** Set by integrity verification; not persisted in the database. */
    private boolean integrityValid;
}
