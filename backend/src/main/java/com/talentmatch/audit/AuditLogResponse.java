package com.talentmatch.audit;

import java.time.Instant;

public record AuditLogResponse(Long id, Long actorId, String actorName, String action, String entityType,
                               Long entityId, String details, Instant createdAt) {

    static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(log.getId(),
            log.getActor() == null ? null : log.getActor().getId(),
            log.getActor() == null ? "System" : log.getActor().getFullName(),
            log.getAction(), log.getEntityType(), log.getEntityId(), log.getDetails(), log.getCreatedAt());
    }
}