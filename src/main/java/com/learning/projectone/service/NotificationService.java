package com.learning.projectone.service;

import com.learning.projectone.dto.response.NotificationResponse;
import com.learning.projectone.enums.EventType;

import java.util.List;

public interface NotificationService {

    NotificationResponse createInNewTransaction(
            Long userId, String title, String message, EventType eventType, String referenceCode);

    List<NotificationResponse> getUserNotifications(Long userId);

    long getUnreadCount(Long userId);

    NotificationResponse markAsRead(Long userId, Long notificationId);

    void markAllAsRead(Long userId);
}

