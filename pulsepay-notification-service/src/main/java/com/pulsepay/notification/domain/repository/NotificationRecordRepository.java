package com.pulsepay.notification.domain.repository;

import com.pulsepay.notification.domain.model.NotificationRecord;
import com.pulsepay.notification.domain.model.NotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for accessing and querying NotificationRecord entities in the database.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Repository
public interface NotificationRecordRepository extends JpaRepository<NotificationRecord, UUID> {

    /** Retrieves a notification record by its unique notification ID string. */
    Optional<NotificationRecord> findByNotificationId(String notificationId);

    /** Retrieves all notification records associated with a given account ID. */
    List<NotificationRecord> findByAccountId(String accountId);

    /** Retrieves all notification records with the specified delivery status. */
    List<NotificationRecord> findByStatus(NotificationStatus status);

    /** Retrieves all notification records in a given status with retry count below the specified threshold. */
    List<NotificationRecord> findByStatusAndRetryCountLessThan(NotificationStatus status, int retryCount);
}
