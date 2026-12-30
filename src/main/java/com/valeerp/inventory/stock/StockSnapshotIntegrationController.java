package com.valeerp.inventory.stock;

import com.valeerp.inventory.stock.StockSnapshotDtos.ProductReference;
import com.valeerp.inventory.stock.StockSnapshotDtos.StockSnapshot;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/integration/stock")
public class StockSnapshotIntegrationController {

    private final StockSnapshotService snapshotService;

    public StockSnapshotIntegrationController(StockSnapshotService snapshotService) {
        this.snapshotService = snapshotService;
    }

    @GetMapping("/snapshot")
    public StockSnapshot snapshot() {
        return snapshotService.snapshot();
    }

    @GetMapping("/products")
    public List<ProductReference> products(@RequestParam List<Long> ids) {
        return snapshotService.productReferences(ids);
    }
}
