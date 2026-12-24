package com.learning.projectone.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmQrRequest(
        @NotBlank(message = "QR reference is required")
        String qrReference,

        @Size(max = 100)
        String idempotencyKey,

        Boolean applyRoundUp,
        Boolean simulateFailure
) {
}

