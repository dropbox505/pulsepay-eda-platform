package com.pulsepay.fraud.infrastructure.dto;

import com.pulsepay.fraud.domain.model.FraudStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object representing a full fraud record with all evaluation details for API responses.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRecordDto {
    private UUID id;
    private String fraudId;
    private String accountId;
    private String customerId;
    private Double fraudScore;
    private FraudStatus fraudStatus;
    private List<String> riskFactors;
    private String ipAddress;
    private String deviceFingerprint;
    private String geoLocation;
    private Double initialDeposit;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
}
