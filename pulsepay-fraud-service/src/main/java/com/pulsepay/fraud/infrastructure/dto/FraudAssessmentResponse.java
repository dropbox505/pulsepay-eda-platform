package com.pulsepay.fraud.infrastructure.dto;

import com.pulsepay.fraud.domain.model.FraudStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO carrying the fraud assessment result for a given account, including score, status, and risk factors.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudAssessmentResponse {
    private String fraudId;
    private String accountId;
    private String customerId;
    private Double fraudScore;
    private FraudStatus fraudStatus;
    private List<String> riskFactors;
    private String geoLocation;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
}
