package com.pln.backend.repository;

import com.pln.backend.domain.AuditEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {
    long countByEntityId(UUID entityId);
}
