package com.pulsepay.analytics.application.mapper;

import com.pulsepay.analytics.application.dto.AccountAnalyticsResponse;
import com.pulsepay.analytics.application.dto.CustomerJourneyResponse;
import com.pulsepay.analytics.domain.model.AccountAnalytics;
import com.pulsepay.analytics.domain.model.CustomerJourney;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper that converts domain model objects to their corresponding API response DTOs.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Mapper(componentModel = "spring")
public interface AnalyticsMapper {

    /** Maps an AccountAnalytics entity to its API response DTO, ignoring the computed conversionRate field. */
    @Mapping(target = "conversionRate", ignore = true)
    AccountAnalyticsResponse toAccountAnalyticsResponse(AccountAnalytics accountAnalytics);

    /** Maps a CustomerJourney entity to its API response DTO, ignoring the computed averageStepDurationMs field. */
    @Mapping(target = "averageStepDurationMs", ignore = true)
    CustomerJourneyResponse toCustomerJourneyResponse(CustomerJourney customerJourney);
}
