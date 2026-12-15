package com.pulsepay.kyc.service;

import com.pulsepay.kyc.entity.KycRecord;
import com.pulsepay.kyc.entity.KycStatus;
import com.pulsepay.kyc.kafka.producer.KycEventPublisher;
import com.pulsepay.kyc.repository.KycRecordRepository;
import com.pulsepay.kyc.service.KycApplicationService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("KycApplicationService Unit Tests")
class KycApplicationServiceTest {

    @Mock
    private KycRecordRepository kycRecordRepository;

    @Mock
    private KycEventPublisher kycEventPublisher;

    @InjectMocks
    private KycApplicationService kycApplicationService;

    private static final String ACCOUNT_ID = "ACC-001";
    private static final String CUSTOMER_ID = "CUST-001";
    private static final String CUSTOMER_NAME = "John Doe";
    private static final String EMAIL = "john.doe@example.com";
    private static final String KYC_ID = "KYC-TESTID1";

    // -------------------------------------------------------------------------
    // initiateKyc tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("initiateKyc: new account → saves KycRecord with PENDING status and publishes event")
    void initiateKyc_newAccount_savesPendingRecord() {
        // Arrange
        when(kycRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(kycRecordRepository.save(any(KycRecord.class))).thenAnswer(inv -> {
            KycRecord record = inv.getArgument(0);
            return record;
        });

        // Act
        KycRecord result = kycApplicationService.initiateKyc(ACCOUNT_ID, CUSTOMER_ID, CUSTOMER_NAME, EMAIL);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getKycStatus()).isEqualTo(KycStatus.PENDING);
        assertThat(result.getAccountId()).isEqualTo(ACCOUNT_ID);
        assertThat(result.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(result.getCustomerName()).isEqualTo(CUSTOMER_NAME);
        assertThat(result.getEmail()).isEqualTo(EMAIL);
        assertThat(result.getRiskScore()).isEqualTo(0);
        assertThat(result.getKycId()).startsWith("KYC-");

        verify(kycRecordRepository).save(any(KycRecord.class));
        verify(kycEventPublisher).publishKycInitiatedEvent(any());
    }

    @Test
    @DisplayName("initiateKyc: account already exists → returns existing KycRecord without saving")
    void initiateKyc_alreadyExists_returnsExistingRecord() {
        // Arrange
        KycRecord existingRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(true);
        when(kycRecordRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(existingRecord));

        // Act
        KycRecord result = kycApplicationService.initiateKyc(ACCOUNT_ID, CUSTOMER_ID, CUSTOMER_NAME, EMAIL);

        // Assert
        assertThat(result).isEqualTo(existingRecord);
        assertThat(result.getKycId()).isEqualTo(KYC_ID);
        verify(kycRecordRepository, never()).save(any());
        verify(kycEventPublisher, never()).publishKycInitiatedEvent(any());
    }

    @Test
    @DisplayName("initiateKyc: event publisher throws exception → still returns saved record")
    void initiateKyc_publisherThrows_stillReturnsSavedRecord() {
        // Arrange
        when(kycRecordRepository.existsByAccountId(ACCOUNT_ID)).thenReturn(false);
        when(kycRecordRepository.save(any(KycRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("Kafka unavailable"))
                .when(kycEventPublisher).publishKycInitiatedEvent(any());

        // Act - exception from publisher should be caught
        KycRecord result = kycApplicationService.initiateKyc(ACCOUNT_ID, CUSTOMER_ID, CUSTOMER_NAME, EMAIL);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getKycStatus()).isEqualTo(KycStatus.PENDING);
    }

    // -------------------------------------------------------------------------
    // getKycStatus tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getKycStatus: record found → returns KycRecord")
    void getKycStatus_found_returnsRecord() {
        // Arrange
        KycRecord record = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(record));

        // Act
        KycRecord result = kycApplicationService.getKycStatus(ACCOUNT_ID);

        // Assert
        assertThat(result).isEqualTo(record);
        assertThat(result.getKycId()).isEqualTo(KYC_ID);
    }

    @Test
    @DisplayName("getKycStatus: record not found → throws RuntimeException")
    void getKycStatus_notFound_throwsRuntimeException() {
        // Arrange
        when(kycRecordRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> kycApplicationService.getKycStatus(ACCOUNT_ID))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining(ACCOUNT_ID);
    }

    @Test
    @DisplayName("getKycStatus: returns PENDING record")
    void getKycStatus_pending_returnsPendingStatus() {
        // Arrange
        KycRecord pendingRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.findByAccountId(ACCOUNT_ID)).thenReturn(Optional.of(pendingRecord));

        // Act
        KycRecord result = kycApplicationService.getKycStatus(ACCOUNT_ID);

        // Assert
        assertThat(result.getKycStatus()).isEqualTo(KycStatus.PENDING);
    }

    // -------------------------------------------------------------------------
    // approveManualReview tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("approveManualReview: record in MANUAL_REVIEW → status set to APPROVED and event published")
    void approveManualReview_success_setsApproved() {
        // Arrange
        KycRecord kycRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.MANUAL_REVIEW)
                .riskScore(25)
                .verificationSteps(new ArrayList<>())
                .build();

        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.of(kycRecord));
        when(kycRecordRepository.save(any(KycRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        KycRecord result = kycApplicationService.approveManualReview(KYC_ID, "kyc_officer");

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getKycStatus()).isEqualTo(KycStatus.APPROVED);
        assertThat(result.getReviewedBy()).isEqualTo("kyc_officer");
        assertThat(result.getReviewedAt()).isNotNull();

        verify(kycRecordRepository).save(kycRecord);
        // Both manual review event and completed event should be published
        verify(kycEventPublisher).publishKycManualReviewRequestedEvent(any());
        verify(kycEventPublisher).publishKycCompleted(any());
    }

    @Test
    @DisplayName("approveManualReview: record not found → throws RuntimeException")
    void approveManualReview_notFound_throwsRuntimeException() {
        // Arrange
        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> kycApplicationService.approveManualReview(KYC_ID, "kyc_officer"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining(KYC_ID);
    }

    @Test
    @DisplayName("approveManualReview: record not in MANUAL_REVIEW → throws IllegalStateException")
    void approveManualReview_wrongStatus_throwsIllegalStateException() {
        // Arrange
        KycRecord kycRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.PENDING) // Not MANUAL_REVIEW
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.of(kycRecord));

        // Act & Assert
        assertThatThrownBy(() -> kycApplicationService.approveManualReview(KYC_ID, "kyc_officer"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MANUAL_REVIEW");
    }

    @Test
    @DisplayName("approveManualReview: event publisher throws → still returns approved record")
    void approveManualReview_publisherThrows_stillReturnsApproved() {
        // Arrange
        KycRecord kycRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.MANUAL_REVIEW)
                .riskScore(25)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.of(kycRecord));
        when(kycRecordRepository.save(any(KycRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("Kafka unavailable"))
                .when(kycEventPublisher).publishKycManualReviewRequestedEvent(any());

        // Act - exception from publisher should be caught
        KycRecord result = kycApplicationService.approveManualReview(KYC_ID, "kyc_officer");

        // Assert - record should still be APPROVED
        assertThat(result.getKycStatus()).isEqualTo(KycStatus.APPROVED);
    }

    // -------------------------------------------------------------------------
    // submitDocument tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("submitDocument: valid kycId → updates document fields and publishes event")
    void submitDocument_success_updatesDocument() {
        // Arrange
        KycRecord kycRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.of(kycRecord));
        when(kycRecordRepository.save(any(KycRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        KycRecord result = kycApplicationService.submitDocument(KYC_ID, "PASSPORT", "https://s3.example.com/doc.jpg");

        // Assert
        assertThat(result.getDocumentType()).isEqualTo("PASSPORT");
        assertThat(result.getDocumentImageUrl()).isEqualTo("https://s3.example.com/doc.jpg");
        verify(kycEventPublisher).publishKycDocumentUploadedEvent(any());
    }

    @Test
    @DisplayName("submitDocument: kycId not found → throws RuntimeException")
    void submitDocument_notFound_throwsRuntimeException() {
        // Arrange
        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> kycApplicationService.submitDocument(KYC_ID, "PASSPORT", "url"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining(KYC_ID);
    }

    // -------------------------------------------------------------------------
    // getAllKycRecords tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getAllKycRecords: returns paged results")
    void getAllKycRecords_returnsPage() {
        // Arrange
        List<KycRecord> records = List.of(
                KycRecord.builder().kycId("KYC-001").accountId("ACC-001").kycStatus(KycStatus.PENDING).riskScore(0).verificationSteps(new ArrayList<>()).build(),
                KycRecord.builder().kycId("KYC-002").accountId("ACC-002").kycStatus(KycStatus.APPROVED).riskScore(10).verificationSteps(new ArrayList<>()).build()
        );
        Pageable pageable = PageRequest.of(0, 20);
        Page<KycRecord> page = new PageImpl<>(records, pageable, 2);
        when(kycRecordRepository.findAll(pageable)).thenReturn(page);

        // Act
        Page<KycRecord> result = kycApplicationService.getAllKycRecords(pageable);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).hasSize(2);
    }

    // -------------------------------------------------------------------------
    // Additional approveManualReview tests - invalid status transitions
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("approveManualReview: record already APPROVED → throws IllegalStateException")
    void approveManualReview_alreadyApproved_throwsIllegalStateException() {
        // Arrange
        KycRecord kycRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.APPROVED)
                .riskScore(10)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.of(kycRecord));

        // Act & Assert
        assertThatThrownBy(() -> kycApplicationService.approveManualReview(KYC_ID, "kyc_officer"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MANUAL_REVIEW");
    }

    @Test
    @DisplayName("approveManualReview: record in REJECTED status → throws IllegalStateException")
    void approveManualReview_rejected_throwsIllegalStateException() {
        // Arrange
        KycRecord kycRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.REJECTED)
                .riskScore(80)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.of(kycRecord));

        // Act & Assert
        assertThatThrownBy(() -> kycApplicationService.approveManualReview(KYC_ID, "kyc_officer"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MANUAL_REVIEW");
    }

    // -------------------------------------------------------------------------
    // Additional submitDocument tests - different document types
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("submitDocument: NATIONAL_ID document type → updates documentType field correctly")
    void submitDocument_nationalIdDocumentType() {
        // Arrange
        KycRecord kycRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.of(kycRecord));
        when(kycRecordRepository.save(any(KycRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        KycRecord result = kycApplicationService.submitDocument(KYC_ID, "NATIONAL_ID", "https://s3.example.com/id.jpg");

        // Assert
        assertThat(result.getDocumentType()).isEqualTo("NATIONAL_ID");
        assertThat(result.getDocumentImageUrl()).isEqualTo("https://s3.example.com/id.jpg");
        verify(kycEventPublisher).publishKycDocumentUploadedEvent(any());
    }

    @Test
    @DisplayName("submitDocument: DRIVER_LICENSE document type → updates documentType field correctly")
    void submitDocument_driverLicenseDocumentType() {
        // Arrange
        KycRecord kycRecord = KycRecord.builder()
                .kycId(KYC_ID)
                .accountId(ACCOUNT_ID)
                .customerId(CUSTOMER_ID)
                .kycStatus(KycStatus.PENDING)
                .riskScore(0)
                .verificationSteps(new ArrayList<>())
                .build();
        when(kycRecordRepository.findByKycId(KYC_ID)).thenReturn(Optional.of(kycRecord));
        when(kycRecordRepository.save(any(KycRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        KycRecord result = kycApplicationService.submitDocument(KYC_ID, "DRIVER_LICENSE", "https://s3.example.com/dl.jpg");

        // Assert
        assertThat(result.getDocumentType()).isEqualTo("DRIVER_LICENSE");
        verify(kycEventPublisher).publishKycDocumentUploadedEvent(any());
    }

    // -------------------------------------------------------------------------
    // Additional getAllKycRecords tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getAllKycRecords: empty repository → returns empty page")
    void getAllKycRecords_emptyPage() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20);
        Page<KycRecord> emptyPage = new PageImpl<>(List.of(), pageable, 0);
        when(kycRecordRepository.findAll(pageable)).thenReturn(emptyPage);

        // Act
        Page<KycRecord> result = kycApplicationService.getAllKycRecords(pageable);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getContent()).isEmpty();
    }
}
