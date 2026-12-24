package com.pulsepay.user.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record EmailVerificationStatusResponse(
        @JsonProperty("email_verified") boolean emailVerified
) {}
