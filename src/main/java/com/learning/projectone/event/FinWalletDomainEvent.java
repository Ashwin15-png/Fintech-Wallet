package com.learning.projectone.event;

import com.learning.projectone.enums.EventType;

import java.time.Instant;
import java.util.Map;

public record FinWalletDomainEvent(
        Long userId,
        boolean broadcastToAdmins,
        EventType eventType,
        String title,
        String message,
        String referenceCode,
        Map<String, Object> data,
        boolean persistNotification,
        Instant timestamp
) {
    public static FinWalletDomainEvent userEvent(
            Long userId,
            EventType eventType,
            String title,
            String message,
            String referenceCode,
            Map<String, Object> data,
            boolean persistNotification) {
        return new FinWalletDomainEvent(
                userId, true, eventType, title, message, referenceCode,
                data != null ? data : Map.of(), persistNotification, Instant.now());
    }
}

