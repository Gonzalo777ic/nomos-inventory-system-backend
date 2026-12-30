package com.valeerp.inventory.valuation;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.catalog.model.Product;
import com.valeerp.inventory.service.model.Warehouse;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.inventory.service.repository.WarehouseRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Kardex valorizado de un producto en un almacén. */
@Service
public class KardexService {

    private final InventoryMovementRepository movementRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;

    public KardexService(InventoryMovementRepository movementRepository,
                         ProductRepository productRepository,
                         WarehouseRepository warehouseRepository) {
        this.movementRepository = movementRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
    }

    @Transactional(readOnly = true)
    public Kardex kardex(Long productId, Long warehouseId, LocalDate from, LocalDate to) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new DomainException("El producto no existe"));
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new DomainException("El almacén no existe"));
        if (from != null && to != null && to.isBefore(from)) {
            throw new DomainException("La fecha final no puede ser anterior a la inicial");
        }
        LocalDateTime start = from == null ? null : from.atStartOfDay();
        LocalDateTime end = to == null ? null : to.plusDays(1).atStartOfDay();

        WeightedAverageLedger ledger = WeightedAverageLedger.start(product);
        List<KardexRow> rows = new ArrayList<>();
        int balance = 0;
        int opening = 0;
        Money openingCost = ledger.average();
        int totalIn = 0;
        int totalOut = 0;
        for (InventoryMovement movement : movementRepository.findLedgerByProduct(productId)) {
            LocalDateTime when = movement.getMovementDate();
            if (end != null && !when.isBefore(end)) {
                break;
            }
            WeightedAverageLedger.Step step = ledger.replay(movement, product);
            boolean before = start != null && when.isBefore(start);
            if (before) {
                openingCost = step.averageAfter();
            }
            if (!warehouseId.equals(movement.getWarehouseId())) {
                continue;
            }
            int delta = movement.getQuantityChange();
            balance += delta;
            if (before) {
                opening = balance;
                continue;
            }
            int in = Math.max(delta, 0);
            int out = Math.max(-delta, 0);
            totalIn += in;
            totalOut += out;
            rows.add(new KardexRow(
                    movement.getId(), when, movement.getOperationType(), movement.getReason(),
                    movement.getReferenceService(), movement.getReferenceId(),
                    movement.getLotNumber(), movement.getSerialNumber(), movement.getInternalLocationId(),
                    in, out, balance, step.unitCost(),
                    WeightedAverageLedger.valueOf(step.unitCost(), delta == 0 ? ledger.quantity() : Math.abs(delta)),
                    step.averageAfter(),
                    WeightedAverageLedger.valueOf(step.averageAfter(), balance),
                    movement.isCancelled()));
        }
        return new Kardex(product.getId(), product.getSku(), product.getName(), warehouse.getId(),
                warehouse.getName(), from, to, opening, WeightedAverageLedger.valueOf(openingCost, opening),
                totalIn, totalOut, balance, ledger.average(),
                WeightedAverageLedger.valueOf(ledger.average(), balance), rows);
    }

    public record KardexRow(
            Long movementId,
            LocalDateTime date,
            OperationType operationType,
            String reason,
            String referenceService,
            Long referenceId,
            String lotNumber,
            String serialNumber,
            Long internalLocationId,
            int quantityIn,
            int quantityOut,
            int balance,
            Money unitCost,
            Money movementValue,
            Money averageCost,
            Money balanceValue,
            boolean cancelled
    ) {
    }

    public record Kardex(
            Long productId,
            String productSku,
            String productName,
            Long warehouseId,
            String warehouseName,
            LocalDate from,
            LocalDate to,
            int openingBalance,
            Money openingValue,
            int totalIn,
            int totalOut,
            int closingBalance,
            Money averageCost,
            Money closingValue,
            List<KardexRow> rows
    ) {
    }
}
