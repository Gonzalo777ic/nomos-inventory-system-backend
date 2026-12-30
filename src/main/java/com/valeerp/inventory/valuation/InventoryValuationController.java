package com.valeerp.inventory.valuation;

import com.valeerp.inventory.InventoryAccess;
import com.valeerp.inventory.valuation.InventoryValuationService.ValuationSnapshot;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/inventory/valuation")
public class InventoryValuationController {

    private final InventoryValuationService valuationService;

    public InventoryValuationController(InventoryValuationService valuationService) {
        this.valuationService = valuationService;
    }

    @GetMapping
    @PreAuthorize(InventoryAccess.READ)
    public ValuationSnapshot snapshot(
            @RequestParam(defaultValue = "PERPETUAL") InventoryValuationMode mode,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return valuationService.snapshot(mode, warehouseId, asOf);
    }
}
