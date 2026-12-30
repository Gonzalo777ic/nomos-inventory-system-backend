package com.valeerp.inventory.adapter;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.StockService;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.inventory.stock.FefoAllocationService;
import com.valeerp.kernel.Money;
import com.valeerp.integration.mrp.ComponentConsumed;
import com.valeerp.integration.mrp.FinishedGoodProduced;
import com.valeerp.integration.mrp.InventoryMovementPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Traduce los hechos de fabricación a movimientos reales del libro de inventario. */
@Component
public class StockInventoryMovementAdapter implements InventoryMovementPort {

    private final StockService stockService;
    private final FefoAllocationService fefo;

    public StockInventoryMovementAdapter(StockService stockService, FefoAllocationService fefo) {
        this.stockService = stockService;
        this.fefo = fefo;
    }

    @Override
    @Transactional
    public Money publishConsume(ComponentConsumed event) {
        if (event.quantity() <= 0 || !fefo.tracksInventory(event.productId())) {
            return null;
        }
        OperationType type = event.scrap() ? OperationType.SCRAP : OperationType.DELIVERY;
        String reason = (event.scrap() ? "Merma de fabricación " : "Consumo de fabricación ") + event.orderCode();
        List<InventoryMovement> movements = fefo.issue(event.productId(), event.warehouseId(), null,
                event.quantity(), type, reason, event.manufacturingOrderId(), InventoryBookRefs.MANUFACTURING_ORDER);
        BigDecimal total = BigDecimal.ZERO;
        for (InventoryMovement movement : movements) {
            total = total.add(movement.getUnitCost().amount()
                    .multiply(BigDecimal.valueOf(-movement.getQuantityChange())));
        }
        return Money.of(total.divide(BigDecimal.valueOf(event.quantity()), Money.SCALE, Money.ROUNDING),
                movements.get(0).getUnitCost().currency());
    }

    @Override
    @Transactional
    public void publishProduce(FinishedGoodProduced event) {
        if (!fefo.tracksInventory(event.productId())) {
            return;
        }
        stockService.receive(event.productId(), event.warehouseId(), null,
                PRODUCTION_LOT_PREFIX + event.orderCode(), null, event.quantity(),
                event.unitCost(), OperationType.RECEIPT, event.manufacturingOrderId(),
                InventoryBookRefs.MANUFACTURING_ORDER, "Producción " + event.orderCode());
    }
}
