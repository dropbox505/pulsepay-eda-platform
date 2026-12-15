package com.pulsepay.fraud.infrastructure.mapper;

import com.pulsepay.fraud.domain.model.FraudRecord;
import com.pulsepay.fraud.domain.model.FraudRule;
import com.pulsepay.fraud.infrastructure.dto.FraudAssessmentResponse;
import com.pulsepay.fraud.infrastructure.dto.FraudRecordDto;
import com.pulsepay.fraud.infrastructure.dto.FraudRuleDto;
import org.mapstruct.*;

/**
 * MapStruct mapper interface for converting between fraud domain entities and their corresponding DTOs.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface FraudMapper {

    /** Maps a FraudRecord entity to a FraudAssessmentResponse DTO. */
    @Mapping(target = "fraudId", source = "fraudId")
    @Mapping(target = "accountId", source = "accountId")
    @Mapping(target = "customerId", source = "customerId")
    @Mapping(target = "fraudScore", source = "fraudScore")
    @Mapping(target = "fraudStatus", source = "fraudStatus")
    @Mapping(target = "riskFactors", source = "riskFactors")
    @Mapping(target = "geoLocation", source = "geoLocation")
    @Mapping(target = "createdAt", source = "createdAt")
    FraudAssessmentResponse toAssessmentResponse(FraudRecord fraudRecord);

    /** Maps a FraudRecord entity to a FraudRecordDto for full record representation. */
    FraudRecordDto toDto(FraudRecord fraudRecord);

    /** Maps a FraudRule entity to a FraudRuleDto, converting the active flag appropriately. */
    @Mapping(target = "isActive", source = "active")
    FraudRuleDto toRuleDto(FraudRule fraudRule);
}
