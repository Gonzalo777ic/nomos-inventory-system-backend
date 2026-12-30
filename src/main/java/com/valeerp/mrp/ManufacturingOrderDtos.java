package com.valeerp.mrp;

import com.valeerp.kernel.Money;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ManufacturingOrderDtos {

    private ManufacturingOrderDtos() {
    }

    public record CreateRequest(
            @NotBlank @Size(max = 64) String code,
            @NotNull Long bomId,
            @NotNull Long warehouseId,
            @Min(1) int quantityToProduce,
            Money unitCost,
            @Size(max = 500) String notes,
            Long legalEntityId,
            Integer cycle,
            Long clientId,
            @Size(max = 64) String salesOrderRef
    ) {
    }

    public record ReviseRequest(
            @Min(1) int quantityToProduce,
            @Size(max = 500) String notes,
            Integer cycle,
            Long clientId,
            @Size(max = 64) String salesOrderRef
    ) {
    }

    public record MaterialEntryRequest(
            @NotNull Long componentLineId,
            @Min(0) int quantity,
            @Size(max = 255) String reason
    ) {
    }

    public record CycleResponse(int value, String label) {
    }

    public record ComponentLineResponse(
            Long id,
            Long productId,
            int plannedQuantity,
            int consumedQuantity,
            int scrappedQuantity,
            boolean consumptionRecorded
    ) {
    }

    public record MaterialEntryResponse(
            Long id,
            Long componentLineId,
            Long productId,
            MoMaterialEntryKind kind,
            int quantity,
            Money unitCost,
            Money totalCost,
            String reason,
            Instant recordedAt,
            String recordedBy
    ) {
    }

    public record Response(
            Long id,
            String code,
            Long bomId,
            Long productId,
            Long warehouseId,
            int quantityToProduce,
            int quantityProduced,
            ManufacturingOrderStatus status,
            Money unitCost,
            String notes,
            Instant confirmedAt,
            Instant startedAt,
            Instant completedAt,
            List<ComponentLineResponse> components,
            Long legalEntityId,
            Integer cycle,
            String cycleLabel,
            Long clientId,
            String salesOrderRef,
            Instant createdAt,
            Instant cancelledAt,
            boolean cancellable,
            boolean componentsConsumed,
            List<MaterialEntryResponse> materialEntries,
            ManufacturingCostComparison costComparison
    ) {
    }
}
