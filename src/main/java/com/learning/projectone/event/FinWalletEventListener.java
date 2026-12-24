package com.learning.projectone.event;

import com.learning.projectone.dto.response.SseEventPayload;
import com.learning.projectone.service.NotificationService;
import com.learning.projectone.service.SseEventService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class FinWalletEventListener {

    private static final Logger log = LoggerFactory.getLogger(FinWalletEventListener.class);

    private final NotificationService notificationService;
    private final SseEventService sseEventService;

    public FinWalletEventListener(
            NotificationService notificationService,
            SseEventService sseEventService) {
        this.notificationService = notificationService;
        this.sseEventService = sseEventService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleDomainEvent(FinWalletDomainEvent event) {
        if (event.persistNotification() && event.userId() != null) {
            try {
                notificationService.createInNewTransaction(
                        event.userId(),
                        event.title(),
                        event.message(),
                        event.eventType(),
                        event.referenceCode()
                );
            } catch (Exception ex) {
                log.warn("Failed to persist notification for user {}: {}", event.userId(), ex.getMessage());
            }
        }

        SseEventPayload payload = new SseEventPayload(
                event.eventType(),
                event.title(),
                event.message(),
                event.referenceCode(),
                event.data(),
                event.timestamp()
        );

        if (event.userId() != null) {
            sseEventService.sendToUser(event.userId(), payload);
        }
        if (event.broadcastToAdmins()) {
            sseEventService.sendToAdmins(payload);
        }
    }
}

