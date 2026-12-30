package com.valeerp.procurement;

import com.valeerp.kernel.Money;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class PurchaseApprovalDtos {

    private PurchaseApprovalDtos() {
    }

    public record LevelRequest(@NotBlank String name, @NotNull Money threshold, @NotNull PurchaseApproverRole approverRole) {
    }

    public record LevelView(Long id, String name, Money threshold, PurchaseApproverRole approverRole, String approverRoleLabel) {
        static LevelView of(PurchaseApprovalLevel level) {
            return new LevelView(level.getId(), level.getName(), level.getThreshold(),
                    level.getApproverRole(), level.getApproverRole().label());
        }
    }

    public record RoleView(PurchaseApproverRole role, String label) {
    }

    public record PendingView(Long orderId, Long supplierId, String supplierName, LocalDate orderDate,
                              LocalDate deliveryDate, Money total, String levelName, String approverRoleLabel,
                              boolean canDecide) {
    }

    public record DecisionView(Long id, Long orderId, String levelName, PurchaseApprovalDecision.Outcome outcome,
                               Money orderTotal, String decidedBy, Instant decidedAt) {
        static DecisionView of(PurchaseApprovalDecision decision) {
            return new DecisionView(decision.getId(), decision.getPurchaseOrderId(), decision.getLevelName(),
                    decision.getOutcome(), decision.getOrderTotal(), decision.getDecidedBy(), decision.getDecidedAt());
        }
    }

    public record Inbox(List<PendingView> pending, List<LevelView> levels, List<RoleView> roles,
                        List<DecisionView> recentDecisions, boolean canManageLevels) {
    }
}
