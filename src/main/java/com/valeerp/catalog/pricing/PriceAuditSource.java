package com.valeerp.catalog.pricing;

import com.valeerp.audit.AuditAction;
import com.valeerp.audit.AuditEntityType;
import com.valeerp.audit.AuditHistoryService.Change;
import com.valeerp.audit.AuditHistoryService.Entry;
import com.valeerp.audit.AuditSnapshot;
import com.valeerp.audit.AuditSource;
import org.springframework.stereotype.Component;

import java.util.List;

/** Expone el historial de precios como historial de auditoría. */
@Component
public class PriceAuditSource implements AuditSource {

    private static final String PRICE_FIELD = "listPrice";

    private final PriceHistoryRepository repository;

    public PriceAuditSource(PriceHistoryRepository repository) {
        this.repository = repository;
    }

    @Override
    public AuditEntityType type() {
        return AuditEntityType.PRICE;
    }

    @Override
    public List<Entry> history(Long entityId) {
        return repository.findByProductIdOrderByChangedAtDescIdDesc(entityId).stream()
                .map(PriceAuditSource::view).toList();
    }

    private static Entry view(PriceHistoryEntry entry) {
        AuditAction action = entry.isRetired() ? AuditAction.RETIRE
                : entry.getPreviousPrice() == null ? AuditAction.CREATE : AuditAction.UPDATE;
        return new Entry(entry.getId(), action, entry.getChangedBy(), entry.getChangedAt(),
                List.of(new Change(PRICE_FIELD, AuditSnapshot.money(entry.getPreviousPrice()),
                        entry.isRetired() ? null : AuditSnapshot.money(entry.getNewPrice()))));
    }
}
