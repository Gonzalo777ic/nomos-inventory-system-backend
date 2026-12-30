package com.valeerp.integration;

import com.valeerp.kernel.Money;

import java.time.LocalDate;
import java.util.List;

/** Operaciones de inventario que abastecimiento necesita al recibir y costear compras. */
public interface PurchaseStockPort {

    /** Ingresa la mercadería recibida y devuelve el lote usado. */
    String receive(StockReceipt receipt);

    /** Suma (o resta, si es negativo) un costo adicional al valor del producto recibido en la orden. */
    Revaluation revalue(Long purchaseOrderId, Long productId, Money amount, Long landedCostId, String reason);

    /** Retira del inventario el valor que un costo adicional capitalizó. */
    Revaluation reverseRevaluation(Long purchaseOrderId, Long productId, Money allocated, Money applied,
                                   Long landedCostId, String reason);

    record StockReceipt(Long purchaseOrderId, Long productId, Long warehouseId, Long internalLocationId,
                        String lotNumber, LocalDate expirationDate, List<String> serialNumbers,
                        int quantity, Money unitCost, String reason) {
    }

    record Revaluation(Money applied, Money averageBefore, Money averageAfter) {
    }
}
