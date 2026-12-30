package com.valeerp.inventory.stock;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.StockService;
import com.valeerp.inventory.location.InternalLocation;
import com.valeerp.inventory.location.InternalLocationRepository;
import com.valeerp.inventory.location.InternalLocationType;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.catalog.model.Product;
import com.valeerp.inventory.service.repository.InventoryItemRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.inventory.stock.FefoPolicy.Allocation;
import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Asigna y descuenta salidas por FEFO; cada movimiento nombra el lote elegido. */
@Service
public class FefoAllocationService {

    private final InventoryItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final InternalLocationRepository locationRepository;
    private final StockQuantityPolicy quantityPolicy;
    private final StockService stockService;
    private final Clock clock;

    public FefoAllocationService(InventoryItemRepository itemRepository,
                                 ProductRepository productRepository,
                                 InternalLocationRepository locationRepository,
                                 StockQuantityPolicy quantityPolicy,
                                 StockService stockService,
                                 Clock clock) {
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
        this.locationRepository = locationRepository;
        this.quantityPolicy = quantityPolicy;
        this.stockService = stockService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public boolean tracksInventory(Long productId) {
        Product product = requireProduct(productId);
        return product.getProductType() == null || product.getProductType().tracksInventory();
    }

    /**
     * @param locationId ubicación concreta o nulo para todo el almacén salvo ubicaciones de merma
     */
    @Transactional(readOnly = true)
    public List<Allocation> allocate(Long productId, Long warehouseId, Long locationId, int quantity,
                                     OperationType type, Map<Long, Integer> alreadyTaken) {
        Product product = requireProduct(productId);
        boolean scrap = type == OperationType.SCRAP;
        LocalDate today = LocalDate.now(clock);
        Set<Long> scrapLocations = locationRepository.findByWarehouseIdOrderByLocationTypeAscCodeAsc(warehouseId)
                .stream()
                .filter(location -> location.getLocationType() == InternalLocationType.SCRAP)
                .map(InternalLocation::getId)
                .collect(Collectors.toSet());
        List<InventoryItem> candidates = itemRepository.findByProductIdAndWarehouseId(productId, warehouseId)
                .stream()
                .filter(item -> locationId == null
                        ? scrap || !scrapLocations.contains(item.getInternalLocationId())
                        : locationId.equals(item.getInternalLocationId()))
                .filter(item -> scrap || !quantityPolicy.isExpired(item.getExpirationDate(), today))
                .toList();
        return FefoPolicy.allocate(candidates, quantity, alreadyTaken, product.getSku());
    }

    @Transactional
    public List<InventoryMovement> issue(Long productId, Long warehouseId, Long locationId, int quantity,
                                         OperationType type, String reason, Long referenceId,
                                         String referenceService) {
        OperationType resolved = type == null ? OperationType.DELIVERY : type;
        return allocate(productId, warehouseId, locationId, quantity, resolved, Map.of()).stream()
                .map(allocation -> stockService.adjustLot(allocation.quant().getId(), -allocation.quantity(),
                        resolved, reason, referenceId, referenceService))
                .toList();
    }

    private Product requireProduct(Long productId) {
        if (productId == null) {
            throw new DomainException("El producto es obligatorio");
        }
        return productRepository.findById(productId)
                .orElseThrow(() -> new DomainException("El producto no existe"));
    }
}
