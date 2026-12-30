package com.valeerp.production;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ProductionOrderDtos {

    private ProductionOrderDtos() {
    }

    public record WriteRequest(
            @NotNull Long legalEntityId,
            @NotNull Integer cycle,
            @NotNull Long clientId,
            String observations,
            Long productId,
            BigDecimal quantityPlanned,
            Long warehouseId,
            Long bomId,
            String code,
            String salesOrderRef
    ) {
    }

    public record LineWriteRequest(
            @NotNull Long productId,
            @NotNull BigDecimal quantityPlanned,
            String salesOrderRef
    ) {
    }

    public record LineQuantityRequest(@NotNull BigDecimal quantityPlanned) {
    }

    public record LineResponse(
            Long id,
            Long productId,
            String productSku,
            String productName,
            String uomName,
            BigDecimal quantityPlanned,
            BigDecimal quantityProduced,
            String salesOrderRef
    ) {
    }

    public record Response(
            Long id,
            Long legalEntityId,
            Integer cycle,
            String cycleLabel,
            Long clientId,
            String observations,
            String status,
            Instant createdAt,
            Instant openedAt,
            Instant finalizedAt,
            Instant cancelledAt,
            List<LineResponse> lines
    ) {
    }
}
