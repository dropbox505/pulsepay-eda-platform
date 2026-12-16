package com.pulsepay.notification.controller;

import com.pulsepay.notification.controller.NotificationController;
import com.pulsepay.notification.dto.NotificationResponse;
import com.pulsepay.notification.dto.NotificationStatusResponse;
import com.pulsepay.notification.entity.NotificationRecord;
import com.pulsepay.notification.entity.NotificationStatus;
import com.pulsepay.notification.entity.NotificationType;
import com.pulsepay.notification.mapper.NotificationMapper;
import com.pulsepay.notification.service.NotificationApplicationService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
@ActiveProfiles("test")
@WithMockUser(roles = "CUSTOMER")
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationApplicationService notificationApplicationService;

    @MockitoBean
    private NotificationMapper notificationMapper;

    // -------------------------------------------------------------------------
    // GET /api/v1/notifications/{accountId}
    // -------------------------------------------------------------------------

    @Test
    void getNotificationHistory_returnsListOfNotifications() throws Exception {
        NotificationRecord record = buildRecord("n1", "acc1");
        NotificationResponse response = buildResponse("n1", "acc1");

        when(notificationApplicationService.getNotificationHistory("acc1"))
                .thenReturn(List.of(record));
        when(notificationMapper.toNotificationResponseList(any()))
                .thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/notifications/acc1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].notificationId", is("n1")));
    }

    @Test
    void getNotificationHistory_emptyList_returns200WithEmptyArray() throws Exception {
        when(notificationApplicationService.getNotificationHistory("accEmpty"))
                .thenReturn(Collections.emptyList());
        when(notificationMapper.toNotificationResponseList(any()))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/notifications/accEmpty")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // -------------------------------------------------------------------------
    // GET /api/v1/notifications/status/{notificationId}
    // -------------------------------------------------------------------------

    @Test
    void getNotificationStatus_found_returns200WithStatusResponse() throws Exception {
        NotificationRecord record = buildRecord("n1", "acc1");
        NotificationStatusResponse statusResponse = buildStatusResponse("n1");

        when(notificationApplicationService.getByNotificationId("n1"))
                .thenReturn(Optional.of(record));
        when(notificationMapper.toNotificationStatusResponse(any()))
                .thenReturn(statusResponse);

        mockMvc.perform(get("/api/v1/notifications/status/n1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationId", is("n1")));
    }

    @Test
    void getNotificationStatus_notFound_returns404() throws Exception {
        when(notificationApplicationService.getByNotificationId("missing"))
                .thenReturn(Optional.empty());

        // GlobalExceptionHandler maps ResourceNotFoundException → 404
        mockMvc.perform(get("/api/v1/notifications/status/missing")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------------------------
    // POST /api/v1/notifications/retry/{notificationId}
    // -------------------------------------------------------------------------

    @Test
    void retryNotification_notFound_returns404() throws Exception {
        when(notificationApplicationService.getByNotificationId("missing"))
                .thenReturn(Optional.empty());

        // GlobalExceptionHandler maps ResourceNotFoundException → 404
        mockMvc.perform(post("/api/v1/notifications/retry/missing"))
                .andExpect(status().isNotFound());
    }

    @Test
    void retryNotification_alreadySent_returns200WithoutRetrying() throws Exception {
        NotificationRecord record = buildRecord("n1", "acc1");
        record.setStatus(NotificationStatus.SENT);
        NotificationResponse response = buildResponse("n1", "acc1");

        when(notificationApplicationService.getByNotificationId("n1"))
                .thenReturn(Optional.of(record));
        when(notificationMapper.toNotificationResponse(any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/notifications/retry/n1"))
                .andExpect(status().isOk());

        // sendEmail/sendSms should NOT have been called
        verify(notificationApplicationService, never()).sendEmail(anyString(), anyString(), anyString());
        verify(notificationApplicationService, never()).sendSms(anyString(), anyString());
    }

    @Test
    void retryNotification_failedSmsRecord_retriesAndReturns200() throws Exception {
        NotificationRecord record = buildRecord("n1", "acc1");
        record.setStatus(NotificationStatus.FAILED);
        record.setNotificationType(NotificationType.SMS);
        NotificationResponse response = buildResponse("n1", "acc1");

        when(notificationApplicationService.getByNotificationId("n1"))
                .thenReturn(Optional.of(record));
        when(notificationApplicationService.saveNotificationRecord(any()))
                .thenReturn(record);
        when(notificationMapper.toNotificationResponse(any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/notifications/retry/n1"))
                .andExpect(status().isOk());

        verify(notificationApplicationService).sendSms(anyString(), anyString());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private NotificationRecord buildRecord(String notificationId, String accountId) {
        return NotificationRecord.builder()
                .notificationId(notificationId)
                .accountId(accountId)
                .customerId("cust1")
                .notificationType(NotificationType.EMAIL)
                .status(NotificationStatus.PENDING)
                .recipient("user@test.com")
                .subject("Test")
                .message("Test body")
                .build();
    }

    private NotificationResponse buildResponse(String notificationId, String accountId) {
        return NotificationResponse.builder()
                .id(UUID.randomUUID())
                .notificationId(notificationId)
                .accountId(accountId)
                .notificationType(NotificationType.EMAIL)
                .status(NotificationStatus.SENT)
                .build();
    }

    private NotificationStatusResponse buildStatusResponse(String notificationId) {
        return NotificationStatusResponse.builder()
                .notificationId(notificationId)
                .accountId("acc1")
                .status(NotificationStatus.SENT)
                .build();
    }

    // -------------------------------------------------------------------------
    // Additional tests
    // -------------------------------------------------------------------------

    @Test
    void getNotificationHistory_withUnrecognisedQueryParams_returns200IgnoringParams() throws Exception {
        // The /{accountId} endpoint has no @RequestParam pagination — extra params are silently ignored
        when(notificationApplicationService.getNotificationHistory("acc1"))
                .thenReturn(Collections.emptyList());
        when(notificationMapper.toNotificationResponseList(any()))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/notifications/acc1")
                        .param("page", "0")
                        .param("size", "10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void retryNotification_failedEmailWithHighRetryCount_attemptsRetryAndReturns200() throws Exception {
        // Controller does NOT gate on retryCount — FAILED with retryCount==3 is still retried
        NotificationRecord record = buildRecord("n1", "acc1");
        record.setStatus(NotificationStatus.FAILED);
        record.setRetryCount(3);
        record.setNotificationType(NotificationType.EMAIL);
        NotificationResponse response = buildResponse("n1", "acc1");

        when(notificationApplicationService.getByNotificationId("n1"))
                .thenReturn(Optional.of(record));
        when(notificationApplicationService.saveNotificationRecord(any()))
                .thenReturn(record);
        when(notificationMapper.toNotificationResponse(any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/notifications/retry/n1"))
                .andExpect(status().isOk());

        verify(notificationApplicationService).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    void retryNotification_failedEmailThrows_returns500AndSavesFailure() throws Exception {
        NotificationRecord record = buildRecord("n1", "acc1");
        record.setStatus(NotificationStatus.FAILED);
        record.setNotificationType(NotificationType.EMAIL);

        when(notificationApplicationService.getByNotificationId("n1"))
                .thenReturn(Optional.of(record));
        doThrow(new RuntimeException("SMTP error"))
                .when(notificationApplicationService)
                .sendEmail(anyString(), anyString(), anyString());
        when(notificationApplicationService.saveNotificationRecord(any()))
                .thenReturn(record);

        mockMvc.perform(post("/api/v1/notifications/retry/n1"))
                .andExpect(status().isInternalServerError());

        // Record should be saved with FAILED status after the exception
        verify(notificationApplicationService).saveNotificationRecord(any());
    }
}
