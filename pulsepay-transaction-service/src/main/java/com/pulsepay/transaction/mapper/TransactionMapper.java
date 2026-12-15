package com.pulsepay.transaction.mapper;

import com.pulsepay.transaction.domain.entity.Transaction;
import com.pulsepay.transaction.domain.enums.TransactionStatus;
import com.pulsepay.transaction.dto.response.TransactionResponse;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/**
 * MapStruct mapper interface for converting Transaction entities to TransactionResponse DTOs.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface TransactionMapper {

    /** Converts a single Transaction entity to a TransactionResponse DTO. */
    TransactionResponse toResponse(Transaction transaction);

    /** Converts a list of Transaction entities to a list of TransactionResponse DTOs. */
    List<TransactionResponse> toResponseList(List<Transaction> transactions);

    /** Sets a human-readable status message on the response based on the transaction status and failure reason. */
    @AfterMapping
    default void setStatusMessage(Transaction source, @MappingTarget TransactionResponse target) {
        if (source.getStatus() == null) return;
        String message = switch (source.getStatus()) {
            case INITIATED   -> "Transaction initiated successfully";
            case PENDING     -> "Transaction is pending processing";
            case PROCESSING  -> "Transaction is being processed";
            case COMPLETED   -> "Transaction completed successfully";
            case FAILED      -> "Transaction failed: " +
                    (source.getFailureReason() != null ? source.getFailureReason() : "Unknown error");
            case REVERSED    -> "Transaction has been reversed";
        };
        target.setStatusMessage(message);
    }
}
