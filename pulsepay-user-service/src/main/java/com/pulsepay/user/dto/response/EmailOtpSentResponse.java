package com.pulsepay.user.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

@Builder
public record EmailOtpSentResponse(
        String message,
        @JsonProperty("expires_in") int expiresIn
) {}
