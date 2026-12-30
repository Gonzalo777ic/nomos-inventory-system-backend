package com.valeerp.procurement;

import com.valeerp.kernel.Money;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Escala de aprobación por monto. Un rol de un nivel superior también resuelve los inferiores. */
public final class PurchaseApprovalPolicy {

    private final List<PurchaseApprovalLevel> levels;

    public PurchaseApprovalPolicy(Collection<PurchaseApprovalLevel> levels) {
        this.levels = levels.stream()
                .sorted(Comparator.comparing((PurchaseApprovalLevel l) -> l.getThreshold().currencyCode())
                        .thenComparing(l -> l.getThreshold().amount()))
                .toList();
    }

    public List<PurchaseApprovalLevel> levels() {
        return levels;
    }

    public Optional<Money> entryThreshold(String currency, Money fallback) {
        return levels.stream()
                .map(PurchaseApprovalLevel::getThreshold)
                .filter(threshold -> threshold.currencyCode().equals(currency))
                .findFirst()
                .or(() -> fallback.currencyCode().equals(currency) ? Optional.of(fallback) : Optional.empty());
    }

    public Optional<PurchaseApprovalLevel> requiredFor(Money total) {
        PurchaseApprovalLevel required = null;
        for (PurchaseApprovalLevel level : levels) {
            if (level.appliesTo(total)) {
                required = level;
            }
        }
        return Optional.ofNullable(required);
    }

    public boolean canDecide(Money total, Collection<String> authorities) {
        Optional<PurchaseApprovalLevel> required = requiredFor(total);
        if (required.isEmpty()) {
            return authorities.contains(PurchaseApproverRole.ROLE_ADMIN.name())
                    || authorities.contains(PurchaseApproverRole.ROLE_COMPRAS.name());
        }
        Money floor = required.get().getThreshold();
        return levels.stream()
                .filter(level -> level.getThreshold().currencyCode().equals(floor.currencyCode()))
                .filter(level -> level.getThreshold().isGreaterThanOrEqual(floor))
                .anyMatch(level -> authorities.contains(level.getApproverRole().name()));
    }
}
