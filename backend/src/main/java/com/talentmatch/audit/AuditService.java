package com.talentmatch.audit;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.common.web.PageResponse;
import com.talentmatch.common.web.Paging;
import com.talentmatch.common.web.Specs;
import com.talentmatch.user.UserRepository;

import jakarta.persistence.criteria.Predicate;

/** Audit trail for actions outside the application workflow (see ARCHITECTURE §5.4). */
@Service
public class AuditService {

    private static final Map<String, String> SORTABLE = Map.of("createdAt", "createdAt", "action", "action");

    private final AuditLogRepository auditLogs;
    private final UserRepository users;

    public AuditService(AuditLogRepository auditLogs, UserRepository users) {
        this.auditLogs = auditLogs;
        this.users = users;
    }

    /** Joins the caller's transaction so the trace is committed or rolled back with the action. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long actorId, String action, String entityType, Long entityId, String details) {
        auditLogs.save(new AuditLog(actorId == null ? null : users.getReferenceById(actorId),
            action, entityType, entityId, details));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(Long actorId, String action, String entityType,
                                                 LocalDate from, LocalDate to, int page, int size, String sort) {
        Specification<AuditLog> spec = (root, query, cb) -> {
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("actor", jakarta.persistence.criteria.JoinType.LEFT);
            }
            List<Predicate> p = new ArrayList<>();
            if (actorId != null) p.add(cb.equal(root.get("actor").get("id"), actorId));
            if (Specs.hasText(action)) p.add(cb.equal(root.get("action"), action.trim()));
            if (Specs.hasText(entityType)) p.add(cb.equal(root.get("entityType"), entityType.trim()));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.get("createdAt"), Specs.startOfDay(from)));
            if (to != null) p.add(cb.lessThan(root.get("createdAt"), Specs.endOfDay(to)));
            return cb.and(p.toArray(Predicate[]::new));
        };
        return PageResponse.of(
            auditLogs.findAll(spec, Paging.of(page, size, sort, SORTABLE, Sort.by(Sort.Direction.DESC, "createdAt"))),
            AuditLogResponse::from);
    }
}