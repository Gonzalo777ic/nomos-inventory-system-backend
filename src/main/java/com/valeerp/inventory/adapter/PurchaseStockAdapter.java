package com.valeerp.inventory.adapter;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.StockService;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.catalog.model.Product;
import com.valeerp.inventory.service.repository.InventoryItemRepository;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.inventory.stock.StockLot;
import com.valeerp.inventory.stock.StockLotRepository;
import com.valeerp.inventory.stock.StockSerialRepository;
import com.valeerp.inventory.valuation.MovementCosting;
import com.valeerp.inventory.valuation.WeightedAverageLedger;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.integration.PurchaseStockPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class PurchaseStockAdapter implements PurchaseStockPort {

    private final StockService stockService;
    private final InventoryItemRepository items;
    private final InventoryMovementRepository movements;
    private final StockLotRepository lots;
    private final StockSerialRepository serials;
    private final MovementCosting costing;
    private final Clock clock;

    public PurchaseStockAdapter(StockService stockService, InventoryItemRepository items,
                                InventoryMovementRepository movements, StockLotRepository lots,
                                StockSerialRepository serials, Clock clock) {
        this.stockService = stockService;
        this.items = items;
        this.movements = movements;
        this.lots = lots;
        this.serials = serials;
        this.costing = new MovementCosting(movements);
        this.clock = clock;
    }

    @Override
    @Transactional
    public String receive(StockReceipt receipt) {
        String lotNumber = resolveLot(receipt);
        if (receipt.serialNumbers() == null || receipt.serialNumbers().isEmpty()) {
            enter(receipt, lotNumber, null, receipt.quantity());
        } else {
            for (String serial : receipt.serialNumbers()) {
                if (serials.existsByProductIdAndSerialNumber(receipt.productId(), InventoryItem.normalizeSerial(serial))) {
                    throw new DomainException("El número de serie " + serial + " ya existe para este producto");
                }
                enter(receipt, lotNumber, serial, 1);
            }
        }
        if (receipt.expirationDate() != null) {
            for (InventoryItem quant : items.findByProductIdAndLotNumber(receipt.productId(), lotNumber)) {
                if (quant.getExpirationDate() == null) {
                    quant.rescheduleExpiration(receipt.expirationDate());
                    items.save(quant);
                }
            }
        }
        return lotNumber;
    }

    private String resolveLot(StockReceipt receipt) {
        boolean named = receipt.lotNumber() != null && !receipt.lotNumber().isBlank();
        String lotNumber = InventoryItem.normalizeLot(named
                ? receipt.lotNumber()
                : "OC-" + receipt.purchaseOrderId() + "-" + receipt.productId());
        LocalDate wanted = receipt.expirationDate();
        if (wanted == null) {
            return lotNumber;
        }
        LocalDate current = lots.findByProductIdAndLotNumber(receipt.productId(), lotNumber)
                .map(StockLot::getExpirationDate).orElse(null);
        if (current == null || current.equals(wanted)) {
            return lotNumber;
        }
        if (named) {
            throw new DomainException("El lote " + lotNumber + " ya vence el " + current);
        }
        // Una recepción parcial con otro vencimiento abre su propio lote.
        return lotNumber + "-" + wanted.format(DateTimeFormatter.BASIC_ISO_DATE);
    }

    private void enter(StockReceipt receipt, String lotNumber, String serial, int quantity) {
        stockService.receive(receipt.productId(), receipt.warehouseId(), receipt.internalLocationId(),
                lotNumber, serial, quantity, receipt.unitCost(), OperationType.RECEIPT,
                receipt.purchaseOrderId(), InventoryBookRefs.PROCUREMENT, receipt.reason(),
                receipt.expirationDate());
    }

    @Override
    @Transactional
    public Revaluation revalue(Long purchaseOrderId, Long productId, Money amount, Long landedCostId, String reason) {
        return adjust(purchaseOrderId, productId, amount, null, landedCostId, reason);
    }

    @Override
    @Transactional
    public Revaluation reverseRevaluation(Long purchaseOrderId, Long productId, Money allocated, Money applied,
                                          Long landedCostId, String reason) {
        Money zero = Money.zero(allocated.currency());
        return adjust(purchaseOrderId, productId, zero.minus(allocated), zero.minus(applied), landedCostId, reason);
    }

    private Revaluation adjust(Long purchaseOrderId, Long productId, Money amount, Money fixedApplied,
                               Long landedCostId, String reason) {
        List<InventoryMovement> receipts = movements
                .findByReferenceServiceAndReferenceId(InventoryBookRefs.PROCUREMENT, purchaseOrderId).stream()
                .filter(movement -> !movement.isCancelled() && movement.getQuantityChange() > 0
                        && productId.equals(movement.getProduct().getId()))
                .toList();
        if (receipts.isEmpty()) {
            throw new DomainException("El producto " + productId + " no tiene ingresos de inventario en la orden");
        }
        InventoryMovement source = receipts.get(receipts.size() - 1);
        Product product = source.getProduct();
        int received = receipts.stream().mapToInt(InventoryMovement::getQuantityChange).sum();
        WeightedAverageLedger ledger = costing.current(product);
        Money before = ledger.average();
        if (ledger.quantity() <= 0) {
            throw new DomainException("No queda stock de " + product.getName() + " para absorber el costo adicional");
        }
        // Solo se capitaliza la parte que corresponde a unidades que siguen en stock.
        int covered = Math.min(received, ledger.quantity());
        Money applied = fixedApplied != null ? fixedApplied : covered == received ? amount
                : Money.of(amount.amount().multiply(BigDecimal.valueOf(covered))
                        .divide(BigDecimal.valueOf(received), Money.SCALE, Money.ROUNDING), amount.currency());
        WeightedAverageLedger.Step step = ledger.revalue(applied);

        Money perReceivedUnit = Money.of(amount.amount()
                .divide(BigDecimal.valueOf(received), Money.SCALE, Money.ROUNDING), amount.currency());
        Map<Long, InventoryItem> quants = new LinkedHashMap<>();
        receipts.forEach(movement -> quants.put(movement.getInventoryItem().getId(), movement.getInventoryItem()));
        for (InventoryItem quant : quants.values()) {
            Money cost = quant.getUnitCost();
            if (cost != null && cost.currency().equals(perReceivedUnit.currency())) {
                Money next = cost.plus(perReceivedUnit);
                if (!next.isNegative()) {
                    quant.changeUnitCost(next);
                    items.save(quant);
                }
            }
        }

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime last = movements.findTopByProductIdOrderByMovementDateDescIdDesc(productId)
                .map(InventoryMovement::getMovementDate).orElse(now);
        movements.save(InventoryMovement.revaluation(source, reason, landedCostId, InventoryBookRefs.LANDED_COST,
                last.isAfter(now) ? last : now, step.unitCost(), step.averageAfter()));
        product.adoptLedgerAverageCost(step.averageAfter());
        return new Revaluation(applied, before, step.averageAfter());
    }
}
