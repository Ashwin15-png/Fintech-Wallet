package com.learning.projectone.service;

import com.learning.projectone.dto.response.SseEventPayload;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface SseEventService {

    SseEmitter subscribe(Long userId, boolean isAdmin);

    void sendToUser(Long userId, SseEventPayload payload);

    void sendToAdmins(SseEventPayload payload);

    int activeConnectionsCount();
}

