package com.valeerp.inventory.stock;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryMovement;

/** Etapa del recorrido de un lote o serie. */
public enum TraceStage {
    PURCHASE,
    VENDOR_RETURN,
    PRODUCTION,
    CONSUMPTION,
    TRANSFER,
    SALE,
    CUSTOMER_RETURN,
    DELIVERY,
    SCRAP,
    ADJUSTMENT,
    RECEIPT;

    public static TraceStage of(InventoryMovement movement) {
        String ref = movement.getReferenceService() == null ? "" : movement.getReferenceService();
        return switch (ref) {
            case InventoryBookRefs.PROCUREMENT -> PURCHASE;
            case InventoryBookRefs.VENDOR_RETURN -> VENDOR_RETURN;
            case InventoryBookRefs.SALES -> SALE;
            case InventoryBookRefs.SALE_RETURNS -> CUSTOMER_RETURN;
            case InventoryBookRefs.WAREHOUSE_TRANSFER -> TRANSFER;
            case InventoryBookRefs.MANUFACTURING_ORDER -> movement.getOperationType() == OperationType.RECEIPT
                    ? PRODUCTION : CONSUMPTION;
            default -> switch (movement.getOperationType()) {
                case RECEIPT -> RECEIPT;
                case DELIVERY -> DELIVERY;
                case INTERNAL_TRANSFER -> TRANSFER;
                case SCRAP -> SCRAP;
                case ADJUSTMENT -> ADJUSTMENT;
            };
        };
    }
}
