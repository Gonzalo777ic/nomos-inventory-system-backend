package com.valeerp.inventory.adapter;

import com.valeerp.integration.PurchaseLedgerPort;
import com.valeerp.inventory.StockService;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.inventory.service.model.MovementType;
import com.valeerp.inventory.service.repository.InventoryItemRepository;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Component
public class PurchaseLedgerAdapter implements PurchaseLedgerPort {

    private final InventoryMovementRepository movements;
    private final InventoryItemRepository items;
    private final StockService stock;

    public PurchaseLedgerAdapter(InventoryMovementRepository movements, InventoryItemRepository items,
                                 StockService stock) {
        this.movements = movements;
        this.items = items;
        this.stock = stock;
    }

    @Override
    public boolean hasReceipts(Long purchaseOrderId) {
        return !receipts(purchaseOrderId).isEmpty();
    }

    @Override
    public Optional<LocalDate> lastReceiptDate(Long purchaseOrderId) {
        return receipts(purchaseOrderId).stream()
                .filter(movement -> !movement.isCancelled() && movement.getQuantityChange() != null
                        && movement.getQuantityChange() > 0)
                .map(InventoryMovement::getMovementDate)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .map(LocalDateTime::toLocalDate);
    }

    @Override
    @Transactional(readOnly = true)
    public LotRef lot(Long lotId, Long productId) {
        InventoryItem lot = items.findById(lotId)
                .orElseThrow(() -> new DomainException("El lote no existe"));
        if (!lot.getProduct().getId().equals(productId)) {
            throw new DomainException("El lote no pertenece al producto indicado");
        }
        return new LotRef(lot.getId(), lot.getWarehouse().getId(), lot.getLotNumber(), lot.getQuantity());
    }

    @Override
    public void adjustForVendorReturn(Long lotId, int delta, String reason, Long vendorReturnId) {
        stock.adjustLot(lotId, delta, MovementType.DEVOLUCION_PROVEEDOR, reason, vendorReturnId,
                InventoryBookRefs.VENDOR_RETURN);
    }

    private List<InventoryMovement> receipts(Long purchaseOrderId) {
        return movements.findByReferenceServiceAndReferenceId(InventoryBookRefs.PROCUREMENT, purchaseOrderId);
    }
}
