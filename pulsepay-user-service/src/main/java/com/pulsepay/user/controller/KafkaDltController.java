package com.pulsepay.user.controller;

import com.pulsepay.user.constants.SecurityConstants;
import com.pulsepay.user.constants.UserApiPaths;
import com.pulsepay.user.dto.response.ApiResponse;
import com.pulsepay.user.entity.KafkaDltMessage;
import com.pulsepay.user.service.KafkaDltService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(UserApiPaths.BASE)
@RequiredArgsConstructor
@PreAuthorize("hasRole('" + SecurityConstants.ADMIN_ROLE + "')")
@Tag(name = "Kafka DLT", description = "Kafka Dead Letter Topic management")
@SecurityRequirement(name = SecurityConstants.OPENAPI_BEARER_SCHEME)
public class KafkaDltController {

    private final KafkaDltService kafkaDltService;

    @GetMapping(UserApiPaths.DLT)
    @Operation(summary = "List Kafka DLT messages")
    public ResponseEntity<ApiResponse<Page<KafkaDltMessage>>> list(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(kafkaDltService.findAll(pageable)));
    }

    @GetMapping(UserApiPaths.DLT_BY_ID)
    @Operation(summary = "Get Kafka DLT message details")
    public ResponseEntity<ApiResponse<KafkaDltMessage>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(kafkaDltService.findById(id)));
    }

    @PostMapping(UserApiPaths.DLT_RETRY)
    @Operation(summary = "Immediately retry a Kafka DLT message")
    public ResponseEntity<ApiResponse<KafkaDltMessage>> retry(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(kafkaDltService.retryNow(id)));
    }

    @PostMapping(UserApiPaths.DLT_RESOLVE)
    @Operation(summary = "Mark a Kafka DLT message as resolved")
    public ResponseEntity<ApiResponse<KafkaDltMessage>> resolve(@PathVariable UUID id) {
        kafkaDltService.resolve(id);
        return ResponseEntity.ok(ApiResponse.success(kafkaDltService.findById(id)));
    }
}
