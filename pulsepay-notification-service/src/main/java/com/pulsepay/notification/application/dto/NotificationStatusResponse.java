package com.pulsepay.notification.application.dto;

import com.pulsepay.notification.domain.model.NotificationStatus;
import com.pulsepay.notification.domain.model.NotificationType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO transferring the current status and metadata of a specific notification to API callers.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationStatusResponse {

    private String notificationId;
    private String accountId;
    private String customerId;
    private NotificationType notificationType;
    private NotificationStatus status;
    private int retryCount;
    private String failureReason;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime sentAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
}
