package com.learning.projectone.dto.response;

import com.learning.projectone.enums.EventType;

import java.time.Instant;
import java.util.Map;

public record SseEventPayload(
        EventType eventType,
        String title,
        String message,
        String referenceCode,
        Map<String, Object> data,
        Instant timestamp
) {
}

