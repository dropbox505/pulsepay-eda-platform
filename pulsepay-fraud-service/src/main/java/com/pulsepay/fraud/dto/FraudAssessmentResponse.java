package com.pulsepay.fraud.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.pulsepay.fraud.entity.FraudStatus;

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
