package com.valeerp.audit;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.SoftDeletable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** Historial por registro. */
@Service
public class AuditHistoryService {

    private final AuditHistoryRepository repository;
    private final List<AuditSource> sources;
    private final Clock clock;

    public AuditHistoryService(AuditHistoryRepository repository, List<AuditSource> sources, Clock clock) {
        this.repository = repository;
        this.sources = sources;
        this.clock = clock;
    }

    @Transactional
    public void record(AuditEntityType type, SoftDeletable entity, AuditAction action,
                       AuditSnapshot before, AuditSnapshot after) {
        List<AuditFieldChange> changes = before.changesTo(after);
        if (changes.isEmpty() && action == AuditAction.UPDATE) {
            return;
        }
        repository.save(AuditHistoryEntry.record(entity.getCompanyId(), type, entity.getId(), action,
                Actors.current(), clock.instant(), changes));
    }

    @Transactional(readOnly = true)
    public List<Entry> history(AuditEntityType type, Long entityId) {
        for (AuditSource source : sources) {
            if (source.type() == type) {
                return source.history(entityId);
            }
        }
        return repository.findByEntityTypeAndEntityIdOrderByOccurredAtDescIdDesc(type, entityId).stream()
                .map(AuditHistoryService::view).toList();
    }

    private static Entry view(AuditHistoryEntry entry) {
        return new Entry(entry.getId(), entry.getAction(), entry.getActor(), entry.getOccurredAt(),
                entry.getChanges().stream()
                        .map(change -> new Change(change.getField(), change.getOldValue(), change.getNewValue()))
                        .toList());
    }

    public record Entry(Long id, AuditAction action, String actor, Instant occurredAt, List<Change> changes) {
    }

    public record Change(String field, String oldValue, String newValue) {
    }
}
