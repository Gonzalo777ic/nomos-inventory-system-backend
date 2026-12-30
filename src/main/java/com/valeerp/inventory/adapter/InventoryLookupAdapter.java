package com.valeerp.inventory.adapter;

import com.valeerp.integration.InventoryLookupPort;
import com.valeerp.inventory.service.model.Warehouse;
import com.valeerp.inventory.service.repository.InventoryItemRepository;
import com.valeerp.inventory.service.repository.WarehouseRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class InventoryLookupAdapter implements InventoryLookupPort {

    private final WarehouseRepository warehouses;
    private final InventoryItemRepository items;

    public InventoryLookupAdapter(WarehouseRepository warehouses, InventoryItemRepository items) {
        this.warehouses = warehouses;
        this.items = items;
    }

    @Override
    public Optional<WarehouseRef> warehouse(Long warehouseId) {
        return warehouseId == null ? Optional.empty() : warehouses.findById(warehouseId).map(InventoryLookupAdapter::ref);
    }

    @Override
    public Optional<WarehouseRef> mainWarehouse() {
        return warehouses.findByIsMainTrue().map(InventoryLookupAdapter::ref);
    }

    @Override
    public Optional<WarehouseRef> mainWarehouse(Long companyId) {
        return warehouses.findByCompanyIdAndIsMainTrue(companyId).map(InventoryLookupAdapter::ref);
    }

    @Override
    @Transactional
    public void ensureMainWarehouse(Long companyId, String code, String name, String address) {
        if (warehouses.findByIsMainTrue().isEmpty()) {
            warehouses.save(Warehouse.open(companyId, null, code, name, address, true));
        }
    }

    @Override
    public int onHand(Long productId) {
        Integer total = items.calculateTotalStockByProductId(productId);
        return total == null ? 0 : total;
    }

    private static WarehouseRef ref(Warehouse warehouse) {
        return new WarehouseRef(warehouse.getId(), warehouse.getCompanyId(), warehouse.getLocationAddress());
    }
}
