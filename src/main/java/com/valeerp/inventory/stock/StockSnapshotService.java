package com.valeerp.inventory.stock;

import com.valeerp.inventory.reorder.ReorderRule;
import com.valeerp.inventory.reorder.ReorderRuleRepository;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.model.UnitOfMeasure;
import com.valeerp.inventory.service.model.Warehouse;
import com.valeerp.inventory.service.repository.InventoryItemRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.catalog.repository.UnitOfMeasureRepository;
import com.valeerp.inventory.service.repository.WarehouseRepository;
import com.valeerp.inventory.stock.StockSnapshotDtos.ProductReference;
import com.valeerp.inventory.stock.StockSnapshotDtos.StockSnapshot;
import com.valeerp.inventory.stock.StockSnapshotDtos.StockSnapshotRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Existencias agregadas por producto y almacén.
 * El mínimo sale de la regla de reposición del almacén o, en su defecto,
 * del umbral del producto evaluado sobre su existencia total.
 */
@Service
public class StockSnapshotService {

    private final InventoryItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final UnitOfMeasureRepository unitRepository;
    private final ReorderRuleRepository reorderRuleRepository;
    private final StockQuantityPolicy quantityPolicy;
    private final Clock clock;

    public StockSnapshotService(InventoryItemRepository itemRepository,
                                ProductRepository productRepository,
                                WarehouseRepository warehouseRepository,
                                UnitOfMeasureRepository unitRepository,
                                ReorderRuleRepository reorderRuleRepository,
                                StockQuantityPolicy quantityPolicy,
                                Clock clock) {
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.unitRepository = unitRepository;
        this.reorderRuleRepository = reorderRuleRepository;
        this.quantityPolicy = quantityPolicy;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public StockSnapshot snapshot() {
        Map<Long, Product> products = new LinkedHashMap<>();
        for (Product product : productRepository.findAll()) {
            if (!product.isRetired() && tracksInventory(product)) {
                products.put(product.getId(), product);
            }
        }
        Map<Long, Warehouse> warehouses = new HashMap<>();
        for (Warehouse warehouse : warehouseRepository.findAll()) {
            if (!warehouse.isRetired()) {
                warehouses.put(warehouse.getId(), warehouse);
            }
        }
        Map<Long, String> units = new HashMap<>();
        for (UnitOfMeasure unit : unitRepository.findAll()) {
            units.put(unit.getId(), unit.getAbbreviation());
        }

        Map<Key, Totals> totals = new LinkedHashMap<>();
        Map<Long, Integer> onHandByProduct = new HashMap<>();
        for (InventoryItem item : itemRepository.findAll()) {
            if (item.isRetired() || item.getProduct() == null || item.getWarehouse() == null) {
                continue;
            }
            Key key = new Key(item.getProduct().getId(), item.getWarehouse().getId());
            if (!products.containsKey(key.productId()) || !warehouses.containsKey(key.warehouseId())) {
                continue;
            }
            Totals total = totals.computeIfAbsent(key, ignored -> new Totals());
            int onHand = item.getQuantity() == null ? 0 : item.getQuantity();
            total.onHand += onHand;
            total.reserved += item.getReservedQuantity() == null ? 0 : item.getReservedQuantity();
            total.available += item.availableQuantity();
            onHandByProduct.merge(key.productId(), onHand, Integer::sum);
        }

        Map<Key, ReorderRule> rules = new HashMap<>();
        for (ReorderRule rule : reorderRuleRepository.findAll()) {
            Key key = new Key(rule.getProductId(), rule.getWarehouseId());
            if (rule.isRetired() || !products.containsKey(key.productId())
                    || !warehouses.containsKey(key.warehouseId())) {
                continue;
            }
            rules.put(key, rule);
            totals.computeIfAbsent(key, ignored -> new Totals());
        }

        List<StockSnapshotRow> rows = new ArrayList<>();
        Set<Long> covered = new HashSet<>();
        for (Map.Entry<Key, Totals> entry : totals.entrySet()) {
            Key key = entry.getKey();
            Product product = products.get(key.productId());
            covered.add(product.getId());
            rows.add(row(product, warehouses.get(key.warehouseId()), entry.getValue(), rules.get(key),
                    onHandByProduct.getOrDefault(product.getId(), 0), units));
        }
        for (Product product : products.values()) {
            if (!covered.contains(product.getId())) {
                rows.add(row(product, null, new Totals(), null, 0, units));
            }
        }
        rows.sort(Comparator.comparing(StockSnapshotRow::productSku)
                .thenComparing(StockSnapshotRow::warehouseCode));
        return new StockSnapshot(Instant.now(clock), rows, com.valeerp.kernel.company.CompanyContext.current());
    }

    /** Incluye productos dados de baja para conservar el nombre en reportes históricos. */
    @Transactional(readOnly = true)
    public List<ProductReference> productReferences(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return productRepository.findAllById(ids).stream()
                .map(product -> new ProductReference(product.getId(), product.getSku(), product.getName()))
                .toList();
    }

    private StockSnapshotRow row(Product product, Warehouse warehouse, Totals total, ReorderRule rule,
                                 int productOnHand, Map<Long, String> units) {
        int minQty;
        boolean belowMin;
        if (rule != null) {
            minQty = rule.getMinQuantity();
            belowMin = rule.isBelowMinimum(total.onHand);
        } else {
            Integer threshold = product.getMinStockThreshold();
            minQty = threshold == null ? 0 : threshold;
            belowMin = quantityPolicy.isBelowProductThreshold(productOnHand, threshold);
        }
        return new StockSnapshotRow(
                product.getId(),
                product.getSku(),
                product.getName(),
                warehouse == null ? null : warehouse.getId(),
                warehouse == null ? "" : warehouse.getCode(),
                total.onHand,
                total.reserved,
                total.available,
                minQty,
                belowMin,
                units.getOrDefault(product.getUnitOfMeasureId(), "")
        );
    }

    private static boolean tracksInventory(Product product) {
        return product.getProductType() == null || product.getProductType().tracksInventory();
    }

    private record Key(Long productId, Long warehouseId) {
    }

    private static final class Totals {
        private int onHand;
        private int reserved;
        private int available;
    }
}
