package com.pulsepay.notification.controller;

import com.pulsepay.notification.dto.NotificationResponse;
import com.pulsepay.notification.dto.NotificationStatusResponse;
import com.pulsepay.notification.entity.NotificationRecord;
import com.pulsepay.notification.entity.NotificationStatus;
import com.pulsepay.notification.mapper.NotificationMapper;
import com.pulsepay.notification.service.NotificationApplicationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * REST controller exposing endpoints for querying notification history, status, and triggering manual retries.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Notification management API")
public class NotificationController {

    private final NotificationApplicationService notificationApplicationService;
    private final NotificationMapper notificationMapper;

    /** Returns the full notification history list for the specified account ID. */
    @GetMapping("/{accountId}")
    @Operation(summary = "Get notification history for an account",
               description = "Returns all notifications sent for the given account ID")
    public ResponseEntity<List<NotificationResponse>> getNotificationHistory(
            @Parameter(description = "Account ID", required = true)
            @PathVariable String accountId) {

        log.info("Fetching notification history for accountId={}", accountId);
        List<NotificationRecord> records = notificationApplicationService.getNotificationHistory(accountId);
        List<NotificationResponse> responses = notificationMapper.toNotificationResponseList(records);
        return ResponseEntity.ok(responses);
    }

    /** Returns the current delivery status of a notification identified by its unique notification ID. */
    @GetMapping("/status/{notificationId}")
    @Operation(summary = "Get notification status",
               description = "Returns the status of a specific notification by its unique notification ID")
    public ResponseEntity<NotificationStatusResponse> getNotificationStatus(
            @Parameter(description = "Notification ID", required = true)
            @PathVariable String notificationId) {

        log.info("Fetching notification status for notificationId={}", notificationId);
        Optional<NotificationRecord> record = notificationApplicationService.getByNotificationId(notificationId);

        return record
                .map(r -> ResponseEntity.ok(notificationMapper.toNotificationStatusResponse(r)))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification not found with id: " + notificationId));
    }

    @PostMapping("/{notificationId}/read")
    @Operation(summary = "Mark notification as read")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable String notificationId) {
        NotificationRecord record = notificationApplicationService.markAsRead(notificationId);
        return ResponseEntity.ok(notificationMapper.toNotificationResponse(record));
    }

    @PostMapping("/account/{accountId}/read-all")
    @Operation(summary = "Mark all account notifications as read")
    public ResponseEntity<Integer> markAllAsRead(@PathVariable String accountId) {
        return ResponseEntity.ok(notificationApplicationService.markAllAsRead(accountId));
    }

    /** Manually triggers a re-send for a failed or pending notification by its unique notification ID. */
    @PostMapping("/retry/{notificationId}")
    @Operation(summary = "Retry a failed notification",
               description = "Manually triggers a retry for a failed notification")
    public ResponseEntity<NotificationResponse> retryNotification(
            @Parameter(description = "Notification ID", required = true)
            @PathVariable String notificationId) {

        log.info("Manual retry requested for notificationId={}", notificationId);

        NotificationRecord record = notificationApplicationService
                .getByNotificationId(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification not found with id: " + notificationId));

        if (record.getStatus() == NotificationStatus.SENT) {
            log.warn("Notification {} already SENT, skipping retry", notificationId);
            return ResponseEntity.ok(notificationMapper.toNotificationResponse(record));
        }

        try {
            switch (record.getNotificationType()) {
                case EMAIL -> notificationApplicationService.sendEmail(
                        record.getRecipient(), record.getSubject(), record.getMessage());
                case SMS -> notificationApplicationService.sendSms(
                        record.getRecipient(), record.getMessage());
                case PUSH -> log.info("Retrying PUSH notification for recipient={}", record.getRecipient());
            }

            record.setStatus(NotificationStatus.SENT);
            record.setRetryCount(record.getRetryCount() + 1);
            record.setSentAt(java.time.LocalDateTime.now());
            record.setFailureReason(null);
            notificationApplicationService.saveNotificationRecord(record);

            log.info("Manual retry succeeded for notificationId={}", notificationId);
            return ResponseEntity.ok(notificationMapper.toNotificationResponse(record));

        } catch (Exception e) {
            log.error("Manual retry failed for notificationId={}: {}", notificationId, e.getMessage(), e);
            record.setStatus(NotificationStatus.FAILED);
            record.setRetryCount(record.getRetryCount() + 1);
            record.setFailureReason("Manual retry failed: " + e.getMessage());
            notificationApplicationService.saveNotificationRecord(record);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Runtime exception thrown when a requested notification resource cannot be found.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    public static class ResourceNotFoundException extends RuntimeException {
        /** Constructs a ResourceNotFoundException with a descriptive error message. */
        public ResourceNotFoundException(String message) {
            super(message);
        }
    }
}
