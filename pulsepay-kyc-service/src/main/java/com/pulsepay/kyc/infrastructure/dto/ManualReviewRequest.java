package com.pulsepay.kyc.infrastructure.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Data transfer object capturing the reviewer's notes submitted during a KYC manual review approval request.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ManualReviewRequest {
    @NotBlank(message = "Review notes are required")
    private String reviewNotes;
}
