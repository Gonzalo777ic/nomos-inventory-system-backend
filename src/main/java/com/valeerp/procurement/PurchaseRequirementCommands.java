package com.valeerp.procurement;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public final class PurchaseRequirementCommands {

    private PurchaseRequirementCommands() {
    }

    public record Create(
            @NotNull Long legalEntityId,
            @NotNull Long businessUnitId,
            @NotBlank String description,
            @Valid List<Line> lines
    ) {
    }

    public record Line(
            @NotNull Long productId,
            @NotNull @Positive Integer quantity,
            Long reorderRuleId
    ) {
    }

    public record Rewrite(@NotBlank String description) {
    }

    public record Cancel(String reason) {
    }

    public record LinkOrder(@NotNull Long purchaseOrderId) {
    }

    public record LinkRequirement(@NotNull Long requirementId) {
    }
}
