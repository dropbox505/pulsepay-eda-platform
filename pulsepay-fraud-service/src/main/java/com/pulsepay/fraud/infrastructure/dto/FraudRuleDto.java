package com.pulsepay.fraud.infrastructure.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Data Transfer Object representing a fraud rule with its configuration details for API responses.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRuleDto {
    private UUID id;
    private String ruleName;
    private String ruleDescription;
    private Double ruleWeight;
    private boolean isActive;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
}
