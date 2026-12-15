package com.pulsepay.kyc.infrastructure.mapper;

import com.pulsepay.kyc.domain.model.KycRecord;
import com.pulsepay.kyc.domain.model.VerificationStep;
import com.pulsepay.kyc.infrastructure.dto.KycRecordDto;
import com.pulsepay.kyc.infrastructure.dto.KycStatusResponse;
import org.mapstruct.*;

import java.util.List;

/**
 * MapStruct mapper interface converting KYC domain model objects to their DTO representations.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface KycMapper {

    /** Maps a KycRecord domain entity to a KycStatusResponse DTO with status summary fields. */
    @Mapping(target = "kycId", source = "kycId")
    @Mapping(target = "accountId", source = "accountId")
    @Mapping(target = "customerId", source = "customerId")
    @Mapping(target = "kycStatus", source = "kycStatus")
    @Mapping(target = "riskScore", source = "riskScore")
    @Mapping(target = "rejectionReason", source = "rejectionReason")
    @Mapping(target = "createdAt", source = "createdAt")
    @Mapping(target = "updatedAt", source = "updatedAt")
    KycStatusResponse toStatusResponse(KycRecord kycRecord);

    /** Maps a KycRecord domain entity to a full KycRecordDto including verification steps. */
    @Mapping(target = "verificationSteps", source = "verificationSteps")
    KycRecordDto toDto(KycRecord kycRecord);

    /** Maps a single VerificationStep entity to its VerificationStepDto representation. */
    KycRecordDto.VerificationStepDto toStepDto(VerificationStep step);

    /** Maps a list of VerificationStep entities to a list of VerificationStepDto objects. */
    List<KycRecordDto.VerificationStepDto> toStepDtoList(List<VerificationStep> steps);
}
