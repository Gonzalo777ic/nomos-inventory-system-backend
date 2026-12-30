package com.valeerp.inventory.valuation;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.catalog.model.Product;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;

/** Asigna coste unitario y promedio ponderado a cada movimiento nuevo del libro. */
public final class MovementCosting {

    private final InventoryMovementRepository movementRepository;

    public MovementCosting(InventoryMovementRepository movementRepository) {
        this.movementRepository = movementRepository;
    }

    public void value(InventoryMovement movement, Money incomingCost, InventoryMovement reversed) {
        InventoryItem quant = movement.getInventoryItem();
        Product product = quant.getProduct();
        WeightedAverageLedger ledger = current(product);
        if (incomingCost != null && !incomingCost.isZero()
                && !incomingCost.currency().equals(ledger.average().currency())) {
            throw new DomainException("El coste de la entrada debe usar la moneda del producto");
        }
        int delta = movement.getQuantityChange();
        OperationType type = movement.getOperationType();
        WeightedAverageLedger.Step step;
        if (reversed != null && reversed.getUnitCost() != null && type != OperationType.INTERNAL_TRANSFER) {
            step = delta < 0
                    ? ledger.reverseInflow(delta, reversed.getUnitCost())
                    : ledger.apply(delta, type, reversed.getUnitCost(), product);
        } else {
            Money candidate = incomingCost != null ? incomingCost
                    : (ledger.average().isZero() ? quant.getUnitCost() : null);
            step = ledger.apply(delta, type, candidate, product);
        }
        movement.value(step.unitCost(), step.averageAfter());
        if (delta > 0 && (quant.getQuantity() == delta || quant.getUnitCost() == null || quant.getUnitCost().isZero())) {
            quant.changeUnitCost(step.unitCost());
        }
        if (!step.averageAfter().isZero()) {
            product.adoptLedgerAverageCost(step.averageAfter());
        }
    }

    public WeightedAverageLedger current(Product product) {
        InventoryMovement last = movementRepository
                .findTopByProductIdOrderByMovementDateDescIdDesc(product.getId())
                .orElse(null);
        if (last == null) {
            return WeightedAverageLedger.start(product);
        }
        if (last.getAverageCostAfter() != null) {
            Long held = movementRepository.sumHeldQuantity(product.getId(), OperationType.INTERNAL_TRANSFER);
            return WeightedAverageLedger.resume(held == null ? 0 : held.intValue(), last.getAverageCostAfter());
        }
        return WeightedAverageLedger.replayAll(product, movementRepository.findLedgerByProduct(product.getId()));
    }
}
