package com.pulsepay.notification.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO carrying the payload for a manual notification retry request.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRetryRequest {

    @NotBlank(message = "Notification ID is required")
    private String notificationId;

    private String reason;
}
