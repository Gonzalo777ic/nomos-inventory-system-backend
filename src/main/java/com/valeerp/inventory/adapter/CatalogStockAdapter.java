package com.valeerp.inventory.adapter;

import com.valeerp.integration.CatalogStockPort;
import com.valeerp.inventory.service.repository.InventoryItemRepository;
import com.valeerp.inventory.stock.StockSnapshotDtos.StockSnapshotRow;
import com.valeerp.inventory.stock.StockSnapshotService;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class CatalogStockAdapter implements CatalogStockPort {

    private final StockSnapshotService snapshotService;
    private final InventoryItemRepository items;

    public CatalogStockAdapter(StockSnapshotService snapshotService, InventoryItemRepository items) {
        this.snapshotService = snapshotService;
        this.items = items;
    }

    @Override
    public Map<Long, Integer> onHandByProduct() {
        Map<Long, Integer> totals = new HashMap<>();
        for (StockSnapshotRow row : snapshotService.snapshot().rows()) {
            totals.merge(row.productId(), row.onHandQty(), Integer::sum);
        }
        return totals;
    }

    @Override
    public int onHand(Long productId) {
        Integer total = items.calculateTotalStockByProductId(productId);
        return total == null ? 0 : total;
    }
}
