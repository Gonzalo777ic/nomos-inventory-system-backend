package com.valeerp.inventory.stock;

import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.kernel.DomainException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Selección FEFO: primero el lote que vence antes; sin vencimiento, al final por antigüedad.
 * El resultado nombra cada lote asignado.
 */
public final class FefoPolicy {

    public static final Comparator<InventoryItem> ORDER = Comparator
            .comparing(InventoryItem::getExpirationDate, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
            .thenComparing(InventoryItem::getEntryDate, Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder()))
            .thenComparing(InventoryItem::getId, Comparator.nullsLast(Comparator.<Long>naturalOrder()));

    private FefoPolicy() {
    }

    public record Allocation(InventoryItem quant, int quantity) {
    }

    public static List<Allocation> allocate(List<InventoryItem> candidates, int quantity,
                                            Map<Long, Integer> alreadyTaken, String productLabel) {
        if (quantity <= 0) {
            throw new DomainException("La cantidad a asignar debe ser mayor que cero");
        }
        List<InventoryItem> ordered = candidates.stream().sorted(ORDER).toList();
        List<Allocation> result = new ArrayList<>();
        int pending = quantity;
        for (InventoryItem quant : ordered) {
            if (pending == 0) {
                break;
            }
            int free = quant.availableQuantity() - alreadyTaken.getOrDefault(quant.getId(), 0);
            if (free <= 0) {
                continue;
            }
            int take = Math.min(free, pending);
            result.add(new Allocation(quant, take));
            pending -= take;
        }
        if (pending > 0) {
            throw new DomainException("Stock disponible insuficiente para " + productLabel
                    + ": faltan " + pending + " unidades");
        }
        return result;
    }
}
