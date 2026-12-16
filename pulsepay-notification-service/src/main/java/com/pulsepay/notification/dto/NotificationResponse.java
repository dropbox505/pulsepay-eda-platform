package com.pulsepay.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.pulsepay.notification.entity.NotificationStatus;
import com.pulsepay.notification.entity.NotificationType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO representing the full details of a notification record returned to API consumers.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {

    private UUID id;
    private String notificationId;
    private String accountId;
    private String customerId;
    private NotificationType notificationType;
    private String subject;
    private String message;
    private String recipient;
    private NotificationStatus status;
    private int retryCount;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime sentAt;

    private String failureReason;

    private boolean read;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime readAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
}
