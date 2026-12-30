package com.valeerp.inventory.stock;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.location.InternalLocation;
import com.valeerp.inventory.location.InternalLocationRepository;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.catalog.model.Product;
import com.valeerp.inventory.service.repository.InventoryItemRepository;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.integration.PurchaseSupplierLookupPort;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Recorrido completo de un lote o número de serie, de la compra a la venta. */
@Service
public class TraceabilityService {

    private final StockLotRepository lotRepository;
    private final StockSerialRepository serialRepository;
    private final InventoryMovementRepository movementRepository;
    private final InventoryItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final PurchaseSupplierLookupPort purchaseSuppliers;
    private final InternalLocationRepository locationRepository;

    public TraceabilityService(StockLotRepository lotRepository, StockSerialRepository serialRepository,
                               InventoryMovementRepository movementRepository,
                               InventoryItemRepository itemRepository, ProductRepository productRepository,
                               PurchaseSupplierLookupPort purchaseSuppliers,
                               InternalLocationRepository locationRepository) {
        this.lotRepository = lotRepository;
        this.serialRepository = serialRepository;
        this.movementRepository = movementRepository;
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
        this.purchaseSuppliers = purchaseSuppliers;
        this.locationRepository = locationRepository;
    }

    @Transactional(readOnly = true)
    public List<TraceCandidate> search(String term) {
        if (term == null || term.isBlank()) {
            return List.of();
        }
        String needle = term.trim().toUpperCase();
        List<TraceCandidate> result = new ArrayList<>();
        Map<Long, Product> products = new HashMap<>();
        for (StockLot lot : lotRepository.findTop50ByLotNumberContainingOrderByLotNumberAsc(needle)) {
            Product product = product(products, lot.getProductId());
            if (product != null && !InventoryItem.isUntrackedLot(lot.getLotNumber())) {
                result.add(new TraceCandidate(product.getId(), product.getSku(), product.getName(),
                        lot.getLotNumber(), null, lot.getExpirationDate()));
            }
        }
        for (StockSerial serial : serialRepository.findTop50BySerialNumberContainingOrderBySerialNumberAsc(needle)) {
            Product product = product(products, serial.getProductId());
            if (product != null) {
                StockLot lot = serial.getLotId() == null ? null : lotRepository.findById(serial.getLotId()).orElse(null);
                result.add(new TraceCandidate(product.getId(), product.getSku(), product.getName(),
                        lot == null ? null : lot.getLotNumber(), serial.getSerialNumber(),
                        lot == null ? null : lot.getExpirationDate()));
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Trace trace(Long productId, String lotNumber, String serialNumber) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new DomainException("El producto no existe"));
        StockLot lot;
        String serial = null;
        List<InventoryMovement> movements;
        List<InventoryItem> quants;
        List<String> serials = List.of();
        if (serialNumber != null && !serialNumber.isBlank()) {
            StockSerial master = serialRepository
                    .findByProductIdAndSerialNumber(productId, InventoryItem.normalizeSerial(serialNumber))
                    .orElseThrow(() -> new DomainException("El número de serie no existe para ese producto"));
            serial = master.getSerialNumber();
            lot = master.getLotId() == null ? null : lotRepository.findById(master.getLotId()).orElse(null);
            movements = movementRepository.findByStockSerialIdOrderByMovementDateAscIdAsc(master.getId());
            quants = itemRepository.findByProductIdAndSerialNumber(productId, serial);
        } else {
            if (lotNumber == null || lotNumber.isBlank()) {
                throw new DomainException("Indica un lote o un número de serie");
            }
            lot = lotRepository.findByProductIdAndLotNumber(productId, InventoryItem.normalizeLot(lotNumber))
                    .orElseThrow(() -> new DomainException("El lote no existe para ese producto"));
            movements = movementRepository.findByStockLotIdOrderByMovementDateAscIdAsc(lot.getId());
            quants = itemRepository.findByProductIdAndLotNumber(productId, lot.getLotNumber());
            serials = serialRepository.findByLotIdOrderBySerialNumberAsc(lot.getId()).stream()
                    .map(StockSerial::getSerialNumber).toList();
        }

        Map<Long, String> locations = new HashMap<>();
        Map<Long, String> suppliers = new HashMap<>();
        List<TraceEvent> events = new ArrayList<>();
        int received = 0;
        int sold = 0;
        for (InventoryMovement movement : movements) {
            TraceStage stage = TraceStage.of(movement);
            String supplier = stage == TraceStage.PURCHASE && movement.getReferenceId() != null
                    ? suppliers.computeIfAbsent(movement.getReferenceId(), this::supplierOf) : null;
            int delta = movement.getQuantityChange();
            if (stage == TraceStage.PURCHASE || stage == TraceStage.PRODUCTION || stage == TraceStage.RECEIPT) {
                received += delta;
            }
            if (stage == TraceStage.SALE || stage == TraceStage.CUSTOMER_RETURN) {
                sold -= delta;
            }
            events.add(new TraceEvent(movement.getId(), movement.getMovementDate(), stage,
                    movement.getOperationType(), movement.getWarehouseId(),
                    locationName(locations, movement.getInternalLocationId()), movement.getLotNumber(),
                    movement.getSerialNumber(), delta, movement.getUnitCost(), movement.getReason(),
                    movement.getReferenceService(), movement.getReferenceId(), supplier, movement.isCancelled()));
        }
        List<TraceStock> stock = quants.stream()
                .filter(quant -> quant.getQuantity() != 0)
                .map(quant -> new TraceStock(quant.getId(), quant.getWarehouse().getId(),
                        locationName(locations, quant.getInternalLocationId()), quant.getSerialNumber(),
                        quant.getQuantity(), quant.getReservedQuantity()))
                .toList();
        int onHand = stock.stream().mapToInt(TraceStock::quantity).sum();
        TraceEvent origin = events.isEmpty() ? null : events.get(0);
        return new Trace(product.getId(), product.getSku(), product.getName(),
                lot == null ? null : lot.getLotNumber(), serial, lot == null ? null : lot.getExpirationDate(),
                origin, received, sold, onHand, serials, stock, events, relatedProduction(movements));
    }

    @Transactional
    public Trace rescheduleExpiration(Long productId, String lotNumber, LocalDate expirationDate) {
        StockLot lot = lotRepository.findByProductIdAndLotNumber(productId, InventoryItem.normalizeLot(lotNumber))
                .orElseThrow(() -> new DomainException("El lote no existe para ese producto"));
        if (InventoryItem.isUntrackedLot(lot.getLotNumber())) {
            throw new DomainException("El stock sin lote no admite fecha de vencimiento");
        }
        lot.rescheduleExpiration(expirationDate);
        for (InventoryItem quant : itemRepository.findByProductIdAndLotNumber(productId, lot.getLotNumber())) {
            quant.rescheduleExpiration(expirationDate);
        }
        return trace(productId, lot.getLotNumber(), null);
    }

    /** Lotes consumidos para fabricar este lote, o lotes fabricados con él. */
    private List<RelatedLot> relatedProduction(List<InventoryMovement> movements) {
        List<RelatedLot> related = new ArrayList<>();
        Map<Long, Boolean> seen = new HashMap<>();
        for (InventoryMovement movement : movements) {
            if (!InventoryBookRefs.MANUFACTURING_ORDER.equals(movement.getReferenceService())
                    || movement.getReferenceId() == null || seen.putIfAbsent(movement.getReferenceId(), true) != null) {
                continue;
            }
            boolean produced = movement.getOperationType() == OperationType.RECEIPT;
            for (InventoryMovement other : movementRepository.findByReferenceServiceAndReferenceId(
                    InventoryBookRefs.MANUFACTURING_ORDER, movement.getReferenceId())) {
                boolean otherProduced = other.getOperationType() == OperationType.RECEIPT;
                if (otherProduced == produced || other.isCancelled()) {
                    continue;
                }
                Product product = other.getProduct();
                related.add(new RelatedLot(movement.getReferenceId(), produced, product.getId(), product.getSku(),
                        product.getName(), other.getLotNumber(), other.getSerialNumber(),
                        Math.abs(other.getQuantityChange())));
            }
        }
        return related;
    }

    private String supplierOf(Long purchaseOrderId) {
        return purchaseSuppliers.supplierNameOf(purchaseOrderId).orElse(null);
    }

    private String locationName(Map<Long, String> cache, Long id) {
        if (id == null) {
            return null;
        }
        return cache.computeIfAbsent(id, key -> locationRepository.findById(key)
                .map(InternalLocation::getCode).orElse("#" + key));
    }

    private Product product(Map<Long, Product> cache, Long id) {
        return cache.computeIfAbsent(id, key -> productRepository.findById(key).orElse(null));
    }

    public record TraceCandidate(Long productId, String productSku, String productName, String lotNumber,
                                 String serialNumber, LocalDate expirationDate) {
    }

    public record TraceEvent(Long movementId, LocalDateTime date, TraceStage stage, OperationType operationType,
                             Long warehouseId, String location, String lotNumber, String serialNumber,
                             int quantityChange, Money unitCost, String reason, String referenceService,
                             Long referenceId, String supplierName, boolean cancelled) {
    }

    public record TraceStock(Long quantId, Long warehouseId, String location, String serialNumber,
                             int quantity, int reservedQuantity) {
    }

    public record RelatedLot(Long manufacturingOrderId, boolean component, Long productId, String productSku,
                             String productName, String lotNumber, String serialNumber, int quantity) {
    }

    public record Trace(Long productId, String productSku, String productName, String lotNumber,
                        String serialNumber, LocalDate expirationDate, TraceEvent origin, int received,
                        int sold, int onHand, List<String> serials, List<TraceStock> stock,
                        List<TraceEvent> events, List<RelatedLot> relatedLots) {
    }
}
