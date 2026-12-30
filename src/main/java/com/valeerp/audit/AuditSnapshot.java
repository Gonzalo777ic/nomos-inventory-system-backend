package com.valeerp.audit;

import com.valeerp.kernel.Money;
import com.valeerp.kernel.SoftDeletable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Valores auditables de un maestro en un instante dado. */
public final class AuditSnapshot {

    private final Map<String, String> values = new LinkedHashMap<>();

    private AuditSnapshot() {
    }

    public static AuditSnapshot empty() {
        return new AuditSnapshot();
    }

    public List<AuditFieldChange> changesTo(AuditSnapshot next) {
        List<AuditFieldChange> changes = new ArrayList<>();
        next.values.forEach((field, value) -> {
            String previous = values.get(field);
            if (!Objects.equals(previous, value)) {
                changes.add(new AuditFieldChange(field, previous, value));
            }
        });
        return changes;
    }

    public static String money(Money money) {
        return money == null ? null : money.amount().toPlainString() + " " + money.currencyCode();
    }

    public AuditSnapshot retirement(SoftDeletable entity) {
        return put("deletedAt", entity.getDeletedAt());
    }

    public AuditSnapshot put(String field, Object value) {
        String text = value instanceof Money money ? money(money) : value == null ? null : String.valueOf(value);
        values.put(field, text);
        return this;
    }
}
