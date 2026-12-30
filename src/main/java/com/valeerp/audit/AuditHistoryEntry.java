package com.valeerp.audit;

import com.valeerp.kernel.company.CompanyScopedEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Cambio inmutable registrado sobre un maestro. */
@Entity
@Table(name = "audit_history", indexes = @Index(name = "ix_audit_history_entity",
        columnList = "entity_type, entity_id, occurred_at"))
public class AuditHistoryEntry extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 16, updatable = false)
    private AuditEntityType entityType;

    @Column(name = "entity_id", nullable = false, updatable = false)
    private Long entityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, updatable = false)
    private AuditAction action;

    @Column(nullable = false, length = 180, updatable = false)
    private String actor;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "audit_history_changes", joinColumns = @JoinColumn(name = "entry_id"))
    @OrderColumn(name = "position")
    private List<AuditFieldChange> changes = new ArrayList<>();

    protected AuditHistoryEntry() {
    }

    public static AuditHistoryEntry record(Long companyId, AuditEntityType type, Long entityId, AuditAction action,
                                           String actor, Instant when, List<AuditFieldChange> changes) {
        AuditHistoryEntry entry = new AuditHistoryEntry();
        entry.assignCompany(companyId);
        entry.entityType = type;
        entry.entityId = entityId;
        entry.action = action;
        entry.actor = actor;
        entry.occurredAt = when;
        entry.changes.addAll(changes);
        return entry;
    }

    @Override
    public Long getId() {
        return id;
    }

    public AuditAction getAction() {
        return action;
    }

    public String getActor() {
        return actor;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public List<AuditFieldChange> getChanges() {
        return List.copyOf(changes);
    }
}
