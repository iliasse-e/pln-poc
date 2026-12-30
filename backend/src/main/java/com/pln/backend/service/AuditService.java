package com.pln.backend.service;

import com.pln.backend.domain.AuditEvent;
import com.pln.backend.repository.AuditEventRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    public void append(String entityType, UUID entityId, String action, String actor, String role,
            String payloadJson) {
        auditEventRepository.save(new AuditEvent(UUID.randomUUID(), entityType, entityId, action,
                actor, role, payloadJson, Instant.now()));
    }
}
