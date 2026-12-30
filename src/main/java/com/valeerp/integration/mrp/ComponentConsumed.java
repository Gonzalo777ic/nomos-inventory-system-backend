package com.valeerp.integration.mrp;

import java.time.Instant;

/**
 * Hecho local: consumo o merma de componente en fabricación.
 * Contrato publicado hacia el libro de inventario vía {@link InventoryMovementPort}.
 */
public record ComponentConsumed(
        Long manufacturingOrderId,
        String orderCode,
        Long warehouseId,
        Long productId,
        int quantity,
        boolean scrap,
        Instant occurredAt
) {
}
