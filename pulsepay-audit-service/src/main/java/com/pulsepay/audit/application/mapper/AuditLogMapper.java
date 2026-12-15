package com.pulsepay.audit.application.mapper;

import com.pulsepay.audit.application.dto.AuditLogResponse;
import com.pulsepay.audit.domain.model.AuditLog;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

/**
 * MapStruct mapper that converts {@link com.pulsepay.audit.domain.model.AuditLog} entities to response DTOs.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Mapper(componentModel = "spring")
public interface AuditLogMapper {

    /**
     * Maps an AuditLog entity to its response DTO.
     * integrityValid defaults to false (computed separately when needed).
     */
    @Mapping(target = "integrityValid", constant = "false")
    AuditLogResponse toResponse(AuditLog auditLog);

    /**
     * Maps a list of entities to response DTOs.
     */
    List<AuditLogResponse> toResponseList(List<AuditLog> auditLogs);
}
