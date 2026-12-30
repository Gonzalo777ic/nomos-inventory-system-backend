package com.valeerp.inventory.valuation;

import com.valeerp.catalog.model.ProductCostingPolicy;
import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.catalog.model.Product;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.util.List;

/**
 * Coste promedio ponderado móvil de un producto sobre todo su stock.
 * Las transferencias entre almacenes no alteran el promedio ni la cantidad global.
 */
public final class WeightedAverageLedger {

    private int quantity;
    private Money average;

    private WeightedAverageLedger(int quantity, Money average) {
        this.quantity = quantity;
        this.average = average;
    }

    public static WeightedAverageLedger start(Product product) {
        return new WeightedAverageLedger(0, Money.zero(currencyOf(product)));
    }

    public static WeightedAverageLedger resume(int quantity, Money average) {
        return new WeightedAverageLedger(quantity, average);
    }

    public static Currency currencyOf(Product product) {
        if (product.getListPrice() != null) {
            return product.getListPrice().currency();
        }
        if (product.getStandardCost() != null) {
            return product.getStandardCost().currency();
        }
        return Currency.PEN;
    }

    public record Step(Money unitCost, Money averageAfter) {
    }

    /**
     * @param incomingCost coste de la entrada; nulo o cero usa el promedio vigente
     */
    public Step apply(int delta, OperationType type, Money incomingCost, Product product) {
        if (type == OperationType.INTERNAL_TRANSFER) {
            Money cost = average.isZero() ? fallback(incomingCost, product) : average;
            if (average.isZero()) {
                average = cost;
            }
            return new Step(cost, average);
        }
        if (delta < 0) {
            Money cost = average.isZero() ? fallback(incomingCost, product) : average;
            quantity += delta;
            return new Step(cost, average);
        }
        Money cost = usable(incomingCost) ? incomingCost : (average.isZero() ? fallback(null, product) : average);
        int before = Math.max(quantity, 0);
        average = ProductCostingPolicy.nextAverageCost(average, before, cost, delta);
        quantity += delta;
        return new Step(cost, average);
    }

    /** Reverso de una entrada: retira el valor que esa entrada aportó. */
    public Step reverseInflow(int delta, Money originalCost) {
        int removed = -delta;
        if (!usable(originalCost) || quantity - removed <= 0) {
            quantity += delta;
            return new Step(usable(originalCost) ? originalCost : average, average);
        }
        BigDecimal remaining = average.amount().multiply(BigDecimal.valueOf(quantity))
                .subtract(originalCost.amount().multiply(BigDecimal.valueOf(removed)));
        quantity += delta;
        if (remaining.signum() >= 0) {
            average = Money.of(remaining.divide(BigDecimal.valueOf(quantity), Money.SCALE, Money.ROUNDING),
                    average.currency());
        }
        return new Step(originalCost, average);
    }

    /** Reparte un ajuste de valor sobre todo el stock vigente sin mover cantidades. */
    public Step revalue(Money adjustment) {
        if (quantity <= 0) {
            throw new com.valeerp.kernel.DomainException("No queda stock para absorber el costo adicional");
        }
        if (!adjustment.currency().equals(average.currency())) {
            throw new com.valeerp.kernel.DomainException("El costo adicional debe usar la moneda del producto");
        }
        BigDecimal units = BigDecimal.valueOf(quantity);
        BigDecimal total = average.amount().multiply(units).add(adjustment.amount());
        if (total.signum() < 0) {
            throw new com.valeerp.kernel.DomainException("El ajuste dejaría el valor del inventario en negativo");
        }
        Money unitAdjustment = Money.of(adjustment.amount().divide(units, Money.SCALE, Money.ROUNDING), average.currency());
        average = Money.of(total.divide(units, Money.SCALE, Money.ROUNDING), average.currency());
        return new Step(unitAdjustment, average);
    }

    /** Reproduce un movimiento ya registrado, incluidos los legados sin coste. */
    public Step replay(InventoryMovement movement, Product product) {
        int delta = movement.getQuantityChange();
        if (movement.getUnitCost() != null && movement.getAverageCostAfter() != null) {
            if (movement.getOperationType() != OperationType.INTERNAL_TRANSFER) {
                quantity += delta;
            }
            average = movement.getAverageCostAfter();
            return new Step(movement.getUnitCost(), average);
        }
        Money legacy = movement.getInventoryItem() == null ? null : movement.getInventoryItem().getUnitCost();
        return apply(delta, movement.getOperationType(), legacy, product);
    }

    public static WeightedAverageLedger replayAll(Product product, List<InventoryMovement> ledger) {
        WeightedAverageLedger state = start(product);
        for (InventoryMovement movement : ledger) {
            state.replay(movement, product);
        }
        return state;
    }

    public int quantity() {
        return quantity;
    }

    public Money average() {
        return average;
    }

    public static Money valueOf(Money unitCost, int quantity) {
        return Money.of(unitCost.amount().multiply(BigDecimal.valueOf(quantity)), unitCost.currency());
    }

    private boolean usable(Money cost) {
        return cost != null && !cost.isZero() && !cost.isNegative()
                && cost.currency().equals(average.currency());
    }

    private Money fallback(Money candidate, Product product) {
        if (usable(candidate)) {
            return candidate;
        }
        if (usable(product.getAverageCost())) {
            return product.getAverageCost();
        }
        if (usable(product.getStandardCost())) {
            return product.getStandardCost();
        }
        return average;
    }
}
