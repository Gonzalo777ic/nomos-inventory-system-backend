package com.valeerp.inventory.valuation;

import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.catalog.model.Product;
import com.valeerp.inventory.service.repository.InventoryItemRepository;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.inventory.transfer.WarehouseTransfer;
import com.valeerp.inventory.transfer.WarehouseTransferLine;
import com.valeerp.inventory.transfer.WarehouseTransferRepository;
import com.valeerp.inventory.transfer.WarehouseTransferStatus;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Valoración del inventario al coste promedio ponderado de cada producto. */
@Service
public class InventoryValuationService {

    private final InventoryItemRepository itemRepository;
    private final InventoryMovementRepository movementRepository;
    private final WarehouseTransferRepository transferRepository;
    private final Clock clock;

    public InventoryValuationService(InventoryItemRepository itemRepository,
                                     InventoryMovementRepository movementRepository,
                                     WarehouseTransferRepository transferRepository,
                                     Clock clock) {
        this.itemRepository = itemRepository;
        this.movementRepository = movementRepository;
        this.transferRepository = transferRepository;
        this.clock = clock;
    }

    private record Key(Long productId, Long warehouseId) {
    }

    @Transactional(readOnly = true)
    public ValuationSnapshot snapshot(InventoryValuationMode mode, Long warehouseId, LocalDate asOf) {
        InventoryValuationMode resolved = mode == null ? InventoryValuationMode.PERPETUAL : mode;
        LocalDate cutoff = resolved == InventoryValuationMode.PERIODIC
                ? (asOf == null ? LocalDate.now(clock) : asOf)
                : null;
        LocalDateTime limit = cutoff == null ? null : cutoff.plusDays(1).atStartOfDay();

        Map<Long, WeightedAverageLedger> ledgers = new LinkedHashMap<>();
        Map<Long, Product> products = new LinkedHashMap<>();
        Map<Key, Integer> ledgerQuantities = new LinkedHashMap<>();
        Map<Long, Integer> ledgerTransit = new LinkedHashMap<>();
        for (InventoryMovement movement : movementRepository.findWholeLedger()) {
            if (limit != null && !movement.getMovementDate().isBefore(limit)) {
                break;
            }
            Product product = movement.getProduct();
            products.putIfAbsent(product.getId(), product);
            ledgers.computeIfAbsent(product.getId(), id -> WeightedAverageLedger.start(product))
                    .replay(movement, product);
            ledgerQuantities.merge(new Key(product.getId(), movement.getWarehouseId()),
                    movement.getQuantityChange(), Integer::sum);
            if (InventoryBookRefs.WAREHOUSE_TRANSFER.equals(movement.getReferenceService())) {
                ledgerTransit.merge(product.getId(), -movement.getQuantityChange(), Integer::sum);
            }
        }

        Map<Key, Integer> quantities = new LinkedHashMap<>();
        Map<Long, Integer> transit = new LinkedHashMap<>();
        if (cutoff != null) {
            quantities.putAll(ledgerQuantities);
            transit.putAll(ledgerTransit);
        } else {
            for (InventoryItem item : itemRepository.findAll()) {
                Product product = item.getProduct();
                products.putIfAbsent(product.getId(), product);
                ledgers.computeIfAbsent(product.getId(), id -> WeightedAverageLedger.resume(
                        item.getQuantity(), item.getUnitCost()));
                quantities.merge(new Key(product.getId(), item.getWarehouse().getId()),
                        item.getQuantity(), Integer::sum);
            }
            for (WarehouseTransfer transfer : transferRepository.findByStatusIn(
                    List.of(WarehouseTransferStatus.SENT, WarehouseTransferStatus.IN_TRANSIT))) {
                for (WarehouseTransferLine line : transfer.getLines()) {
                    transit.merge(line.getProductId(), line.getQuantity(), Integer::sum);
                }
            }
        }

        List<ValuationLine> lines = new ArrayList<>();
        quantities.forEach((key, quantity) -> {
            if (quantity != 0 && (warehouseId == null || warehouseId.equals(key.warehouseId()))) {
                lines.add(line(products.get(key.productId()), key.warehouseId(), quantity,
                        ledgers.get(key.productId()).average(), false));
            }
        });
        if (warehouseId == null) {
            transit.forEach((productId, quantity) -> {
                if (quantity > 0 && products.containsKey(productId)) {
                    lines.add(line(products.get(productId), null, quantity,
                            ledgers.get(productId).average(), true));
                }
            });
        }
        lines.sort(Comparator.comparing(ValuationLine::productSku)
                .thenComparing(line -> line.warehouseId() == null ? Long.MAX_VALUE : line.warehouseId()));

        Map<Currency, Money> totals = new LinkedHashMap<>();
        int totalQuantity = 0;
        for (ValuationLine line : lines) {
            totals.merge(line.lineValue().currency(), line.lineValue(), Money::plus);
            totalQuantity += line.quantity();
        }
        List<Money> totalsByCurrency = totals.isEmpty()
                ? List.of(Money.zero(Currency.PEN)) : List.copyOf(totals.values());
        return new ValuationSnapshot(resolved, warehouseId, cutoff, lines, totalQuantity,
                totalsByCurrency.get(0), totalsByCurrency);
    }

    private static ValuationLine line(Product product, Long warehouseId, int quantity, Money average,
                                      boolean inTransit) {
        return new ValuationLine(product.getId(), product.getSku(), product.getName(), warehouseId,
                quantity, average, WeightedAverageLedger.valueOf(average, quantity), inTransit);
    }

    public record ValuationLine(
            Long productId,
            String productSku,
            String productName,
            Long warehouseId,
            int quantity,
            Money unitCost,
            Money lineValue,
            boolean inTransit
    ) {
    }

    public record ValuationSnapshot(
            InventoryValuationMode mode,
            Long warehouseId,
            LocalDate asOf,
            List<ValuationLine> lines,
            int totalQuantity,
            Money totalValue,
            List<Money> totalsByCurrency
    ) {
    }
}
