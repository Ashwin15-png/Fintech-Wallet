package com.learning.projectone.dto.response;

import com.learning.projectone.enums.EventType;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        String title,
        String message,
        EventType eventType,
        String referenceCode,
        boolean readFlag,
        Instant createdAt
) {
}

