package com.valeerp.inventory;

import com.valeerp.inventory.StockIntegrationController.StockCommand;
import com.valeerp.inventory.StockIntegrationController.StockLine;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.inventory.service.model.Warehouse;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.inventory.service.repository.WarehouseRepository;
import com.valeerp.inventory.stock.FefoAllocationService;
import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Movimientos pedidos por otros contextos. Sin lote explícito, la salida se asigna por FEFO. */
@Service
public class StockIntegrationService {

    private final StockService stockService;
    private final FefoAllocationService fefo;
    private final WarehouseRepository warehouseRepository;
    private final InventoryMovementRepository movementRepository;

    public StockIntegrationService(StockService stockService, FefoAllocationService fefo,
                                   WarehouseRepository warehouseRepository,
                                   InventoryMovementRepository movementRepository) {
        this.stockService = stockService;
        this.fefo = fefo;
        this.warehouseRepository = warehouseRepository;
        this.movementRepository = movementRepository;
    }

    @Transactional
    public void issue(StockCommand command, OperationType type) {
        for (StockLine line : command.lines()) {
            if (hasLot(line)) {
                if (line.warehouseId() == null) {
                    throw new DomainException("Cada línea con lote exige warehouseId");
                }
                stockService.issueNamedLot(line.productId(), line.warehouseId(), line.locationId(),
                        line.lotNumber(), line.serialNumber(), line.quantity(), type, command.reason(),
                        command.referenceId(), command.referenceService());
            } else if (fefo.tracksInventory(line.productId())) {
                fefo.issue(line.productId(), warehouseOf(line), line.locationId(), line.quantity(), type,
                        command.reason(), command.referenceId(), command.referenceService());
            }
        }
    }

    /** Repone en los mismos lotes que salieron con la venta original. */
    @Transactional
    public void restock(StockCommand command) {
        List<InventoryMovement> sold = command.sourceReferenceId() == null ? List.of()
                : movementRepository.findByReferenceServiceAndReferenceId(
                        InventoryBookRefs.POS_RETURNS.equals(command.referenceService())
                                ? InventoryBookRefs.POS : InventoryBookRefs.SALES,
                        command.sourceReferenceId());
        java.util.Map<Long, Integer> used = new java.util.HashMap<>();
        for (StockLine line : command.lines()) {
            if (!fefo.tracksInventory(line.productId())) {
                continue;
            }
            int pending = line.quantity();
            for (InventoryMovement movement : sold) {
                if (pending == 0) {
                    break;
                }
                if (movement.isCancelled() || movement.getQuantityChange() >= 0
                        || !movement.getProduct().getId().equals(line.productId())) {
                    continue;
                }
                int free = -movement.getQuantityChange() - used.getOrDefault(movement.getId(), 0);
                if (free <= 0) {
                    continue;
                }
                int take = Math.min(pending, free);
                used.merge(movement.getId(), take, Integer::sum);
                InventoryItem quant = movement.getInventoryItem();
                stockService.receive(line.productId(), movement.getWarehouseId(), movement.getInternalLocationId(),
                        movement.getLotNumber(), movement.getSerialNumber(), take,
                        movement.getUnitCost() != null ? movement.getUnitCost() : quant.getUnitCost(),
                        OperationType.ADJUSTMENT, command.referenceId(), command.referenceService(),
                        command.reason());
                pending -= take;
            }
            if (pending > 0) {
                stockService.receive(line.productId(), warehouseOf(line), line.locationId(), line.lotNumber(),
                        line.serialNumber(), pending, null, OperationType.ADJUSTMENT, command.referenceId(),
                        command.referenceService(), command.reason());
            }
        }
    }

    private Long warehouseOf(StockLine line) {
        if (line.warehouseId() != null) {
            return line.warehouseId();
        }
        List<Warehouse> mains = warehouseRepository.findAll().stream().filter(Warehouse::isMain).toList();
        if (mains.size() != 1) {
            throw new DomainException("Indica warehouseId: no hay un único almacén principal");
        }
        return mains.get(0).getId();
    }

    private static boolean hasLot(StockLine line) {
        return line.lotNumber() != null && !line.lotNumber().isBlank();
    }
}
