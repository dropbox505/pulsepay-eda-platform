package com.pulsepay.account.infrastructure.mapper;

import com.pulsepay.account.domain.model.Account;
import com.pulsepay.account.interfaces.dto.AccountResponse;
import org.mapstruct.*;

/**
 * MapStruct mapper that converts Account domain entities to AccountResponse DTOs for the API layer.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface AccountMapper {

    /** Maps an Account entity to an AccountResponse DTO, composing the customer name from first and last name. */
    @Mapping(target = "customerId", source = "account.customer.customerId")
    @Mapping(target = "customerName", expression = "java(account.getCustomer().getFirstName() + \" \" + account.getCustomer().getLastName())")
    @Mapping(target = "customerEmail", source = "account.customer.email")
    AccountResponse toResponse(Account account);
}
