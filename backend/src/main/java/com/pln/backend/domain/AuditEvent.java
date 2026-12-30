package com.pln.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_event")
public class AuditEvent {
    @Id
    private UUID id;

    @Column(name = "entity_type", nullable = false, length = 64)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(nullable = false, length = 64)
    private String action;

    @Column(nullable = false, length = 120)
    private String actor;

    @Column(nullable = false, length = 64)
    private String role;

    @Column(name = "payload_json", columnDefinition = "text")
    private String payloadJson;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected AuditEvent() {
    }

    public AuditEvent(UUID id, String entityType, UUID entityId, String action, String actor,
            String role, String payloadJson, Instant occurredAt) {
        this.id = id;
        this.entityType = entityType;
        this.entityId = entityId;
        this.action = action;
        this.actor = actor;
        this.role = role;
        this.payloadJson = payloadJson;
        this.occurredAt = occurredAt;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public String getAction() {
        return action;
    }
}
