package com.learning.projectone.service.impl;

import com.learning.projectone.dto.response.SseEventPayload;
import com.learning.projectone.enums.EventType;
import com.learning.projectone.service.SseEventService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class SseEventServiceImpl implements SseEventService {

    private static final Logger log = LoggerFactory.getLogger(SseEventServiceImpl.class);
    private static final long SSE_TIMEOUT_MS = 30 * 60 * 1000L;

    private final ConcurrentHashMap<Long, CopyOnWriteArrayList<SseEmitter>> userEmitters = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<SseEmitter> adminEmitters = new CopyOnWriteArrayList<>();

    @Override
    public SseEmitter subscribe(Long userId, boolean isAdmin) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        userEmitters.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(emitter);
        if (isAdmin) {
            adminEmitters.add(emitter);
        }

        Runnable cleanup = () -> removeEmitter(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(() -> {
            cleanup.run();
            emitter.complete();
        });
        emitter.onError(ex -> cleanup.run());

        sendSingle(emitter, new SseEventPayload(
                EventType.SYSTEM_HEARTBEAT,
                "Connected to FinWallet Live Stream",
                "Real-time financial event stream active",
                "SSE-INIT",
                Map.of("userId", userId, "admin", isAdmin),
                Instant.now()
        ), userId);

        return emitter;
    }

    @Override
    public void sendToUser(Long userId, SseEventPayload payload) {
        if (userId == null) {
            return;
        }
        List<SseEmitter> emitters = userEmitters.get(userId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            sendSingle(emitter, payload, userId);
        }
    }

    @Override
    public void sendToAdmins(SseEventPayload payload) {
        if (adminEmitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : adminEmitters) {
            sendSingle(emitter, payload, null);
        }
    }

    @Override
    public int activeConnectionsCount() {
        return userEmitters.values().stream().mapToInt(List::size).sum();
    }

    @Scheduled(fixedRate = 25000)
    public void sendHeartbeat() {
        if (userEmitters.isEmpty()) {
            return;
        }
        SseEventPayload ping = new SseEventPayload(
                EventType.SYSTEM_HEARTBEAT,
                "Heartbeat",
                "Stream alive",
                "PING",
                Map.of("connections", activeConnectionsCount()),
                Instant.now()
        );
        userEmitters.forEach((uid, list) -> {
            for (SseEmitter emitter : list) {
                sendSingle(emitter, ping, uid);
            }
        });
    }

    private void sendSingle(SseEmitter emitter, SseEventPayload payload, Long userId) {
        try {
            emitter.send(SseEmitter.event()
                    .name(payload.eventType().name())
                    .data(payload));
        } catch (IOException | IllegalStateException ex) {
            log.debug("Removing disconnected SSE emitter for user {}: {}", userId, ex.getMessage());
            removeEmitter(userId, emitter);
        }
    }

    private void removeEmitter(Long userId, SseEmitter emitter) {
        if (userId != null) {
            CopyOnWriteArrayList<SseEmitter> list = userEmitters.get(userId);
            if (list != null) {
                list.remove(emitter);
                if (list.isEmpty()) {
                    userEmitters.remove(userId, list);
                }
            }
        } else {
            userEmitters.values().forEach(list -> list.remove(emitter));
        }
        adminEmitters.remove(emitter);
    }
}

