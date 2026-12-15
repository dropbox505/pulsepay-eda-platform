package com.pulsepay.notification.application.mapper;

import com.pulsepay.notification.application.dto.NotificationResponse;
import com.pulsepay.notification.application.dto.NotificationStatusResponse;
import com.pulsepay.notification.domain.model.NotificationRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

/**
 * MapStruct mapper that converts NotificationRecord domain entities to response DTOs.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Mapper(componentModel = "spring")
public interface NotificationMapper {

    /** Maps a NotificationRecord entity to a full NotificationResponse DTO. */
    NotificationResponse toNotificationResponse(NotificationRecord record);

    /** Maps a NotificationRecord entity to a lightweight NotificationStatusResponse DTO. */
    @Mapping(target = "notificationId", source = "notificationId")
    @Mapping(target = "accountId", source = "accountId")
    @Mapping(target = "customerId", source = "customerId")
    @Mapping(target = "notificationType", source = "notificationType")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "retryCount", source = "retryCount")
    @Mapping(target = "failureReason", source = "failureReason")
    @Mapping(target = "sentAt", source = "sentAt")
    @Mapping(target = "createdAt", source = "createdAt")
    NotificationStatusResponse toNotificationStatusResponse(NotificationRecord record);

    /** Maps a list of NotificationRecord entities to a list of NotificationResponse DTOs. */
    List<NotificationResponse> toNotificationResponseList(List<NotificationRecord> records);
}
