package com.valeerp.procurement;

import com.valeerp.kernel.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class LandedCostDtos {

    private LandedCostDtos() {
    }

    public record ChargeRequest(@NotNull LandedCostKind kind, String description, @NotNull Money amount) {
    }

    public record CreateRequest(@NotNull Long purchaseOrderId, String reference, @NotNull LocalDate costDate,
                                @NotNull LandedCostAllocationMethod allocationMethod,
                                @NotEmpty List<@Valid @NotNull ChargeRequest> charges) {
    }

    public record ChargeView(Long id, LandedCostKind kind, String kindLabel, String description, Money amount) {
    }

    public record AllocationView(Long productId, String productName, int receivedQuantity, Money receivedValue,
                                 Money allocated, Money landedUnitCost, Money capitalized,
                                 Money averageBefore, Money averageAfter) {
    }

    public record View(Long id, Long purchaseOrderId, String supplierName, String reference, LocalDate costDate,
                       LandedCostAllocationMethod allocationMethod, String allocationMethodLabel,
                       LandedCostStatus status, Money total, Money capitalized, Instant appliedAt,
                       List<ChargeView> charges, List<AllocationView> allocations) {
    }

    public record Option(String value, String label) {
    }

    public record Options(List<Option> kinds, List<Option> methods) {
    }
}
