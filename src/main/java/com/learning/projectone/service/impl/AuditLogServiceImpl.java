package com.learning.projectone.service.impl;

import com.learning.projectone.entity.AuditLog;
import com.learning.projectone.enums.RiskLevel;
import com.learning.projectone.repository.AuditLogRepository;
import com.learning.projectone.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogServiceImpl(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public void log(Long actorUserId, String actorEmail, String action, String entityType,
                    String entityId, String details, RiskLevel riskLevel) {
        persist(actorUserId, actorEmail, action, entityType, entityId, details, riskLevel);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logInNewTransaction(Long actorUserId, String actorEmail, String action, String entityType,
                                    String entityId, String details, RiskLevel riskLevel) {
        persist(actorUserId, actorEmail, action, entityType, entityId, details, riskLevel);
    }

    private void persist(Long actorUserId, String actorEmail, String action, String entityType,
                         String entityId, String details, RiskLevel riskLevel) {
        AuditLog log = new AuditLog();
        log.setActorUserId(actorUserId);
        log.setActorEmail(actorEmail);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDetails(details);
        log.setRiskLevel(riskLevel != null ? riskLevel : RiskLevel.LOW);
        auditLogRepository.save(log);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditLog> getRecentLogs() {
        return auditLogRepository.findTop100ByOrderByCreatedAtDesc();
    }
}

