package com.learning.projectone.service;

import com.learning.projectone.entity.AuditLog;
import com.learning.projectone.enums.RiskLevel;

import java.util.List;

public interface AuditLogService {

    void log(Long actorUserId, String actorEmail, String action, String entityType,
             String entityId, String details, RiskLevel riskLevel);

    void logInNewTransaction(Long actorUserId, String actorEmail, String action, String entityType,
                             String entityId, String details, RiskLevel riskLevel);

    List<AuditLog> getRecentLogs();
}

