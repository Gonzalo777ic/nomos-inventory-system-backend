package com.valeerp.audit;

import org.springframework.data.repository.Repository;

import java.util.List;

public interface AuditHistoryRepository extends Repository<AuditHistoryEntry, Long> {

    AuditHistoryEntry save(AuditHistoryEntry entry);

    List<AuditHistoryEntry> findByEntityTypeAndEntityIdOrderByOccurredAtDescIdDesc(AuditEntityType type, Long entityId);
}
