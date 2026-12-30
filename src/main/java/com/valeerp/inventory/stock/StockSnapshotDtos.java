package com.valeerp.inventory.stock;

import java.time.Instant;
import java.util.List;

/** Contrato publicado para reportes internos de otros contextos. */
public final class StockSnapshotDtos {

    private StockSnapshotDtos() {
    }

    public record StockSnapshotRow(
            Long productId,
            String productSku,
            String productName,
            Long warehouseId,
            String warehouseCode,
            int onHandQty,
            int reservedQty,
            int availableQty,
            int minQty,
            boolean belowMin,
            String uom
    ) {
    }

    public record StockSnapshot(Instant asOf, List<StockSnapshotRow> rows, Long companyId) {
    }

    public record ProductReference(Long id, String sku, String name) {
    }
}
