package com.learning.projectone.dto.request;

import java.math.BigDecimal;

public record DemoActionRequest(
        String userEmail,
        BigDecimal amount,
        String merchantCode,
        String description
) {
}

