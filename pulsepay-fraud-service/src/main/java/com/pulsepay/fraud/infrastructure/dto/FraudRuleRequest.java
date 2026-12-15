package com.pulsepay.fraud.infrastructure.dto;

import jakarta.validation.constraints.*;
import lombok.*;

/**
 * Data Transfer Object for creating a new fraud detection rule, including validation constraints.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRuleRequest {

    @NotBlank(message = "Rule name is required")
    private String ruleName;

    @NotBlank(message = "Rule description is required")
    private String ruleDescription;

    @NotNull(message = "Rule weight is required")
    @DecimalMin(value = "0.0", message = "Weight must be >= 0")
    @DecimalMax(value = "100.0", message = "Weight must be <= 100")
    private Double ruleWeight;

    private boolean active;
}
