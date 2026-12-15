package com.pulsepay.transaction.service;

import com.pulsepay.transaction.dto.request.BulkTransferRequest;
import com.pulsepay.transaction.dto.request.TransactionRequest;
import com.pulsepay.transaction.dto.response.TransactionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

/**
 * Service interface defining the business operations for transaction processing, retrieval, and management.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
public interface TransactionService {

    /** Initiates and processes a new financial transaction, enforcing idempotency and balance updates. */
    TransactionResponse initiateTransaction(TransactionRequest request);

    /** Retrieves a transaction by its unique UUID identifier. */
    TransactionResponse getTransaction(UUID id);

    /** Retrieves a transaction using its human-readable reference number. */
    TransactionResponse getTransactionByReference(String referenceNumber);

    /** Returns a paginated list of all transactions associated with the given account ID. */
    Page<TransactionResponse> getAccountTransactions(UUID accountId, Pageable pageable);

    /** Reverses a completed transaction by its ID and applies compensating balance adjustments. */
    TransactionResponse reverseTransaction(UUID id, String reason);

    /** Processes a bulk fund transfer from one source account to multiple target accounts. */
    List<TransactionResponse> processBulkTransfer(BulkTransferRequest request);

    /** Processes all pending scheduled transactions whose scheduled time has passed. */
    void processScheduledTransactions();
}
