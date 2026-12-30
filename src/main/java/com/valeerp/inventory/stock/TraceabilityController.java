package com.valeerp.inventory.stock;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.inventory.InventoryAccess;
import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.stock.LotExpiryService.ExpiryReport;
import com.valeerp.inventory.stock.LotExpiryService.FefoSuggestion;
import com.valeerp.inventory.stock.TraceabilityService.Trace;
import com.valeerp.inventory.stock.TraceabilityService.TraceCandidate;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/inventory/traceability")
@PreAuthorize(InventoryAccess.READ)
public class TraceabilityController {

    private final TraceabilityService traceabilityService;
    private final LotExpiryService expiryService;

    public TraceabilityController(TraceabilityService traceabilityService, LotExpiryService expiryService) {
        this.traceabilityService = traceabilityService;
        this.expiryService = expiryService;
    }

    @GetMapping
    public Trace trace(@RequestParam Long productId,
                       @RequestParam(required = false) String lotNumber,
                       @RequestParam(required = false) String serialNumber) {
        return traceabilityService.trace(productId, lotNumber, serialNumber);
    }

    @GetMapping("/search")
    public List<TraceCandidate> search(@RequestParam String term) {
        return traceabilityService.search(term);
    }

    @GetMapping("/expiring")
    public ExpiryReport expiring(@RequestParam(required = false) Long warehouseId,
                                 @RequestParam(required = false) Integer days) {
        return expiryService.report(warehouseId, days);
    }

    @GetMapping("/fefo")
    public List<FefoSuggestion> fefo(@RequestParam Long productId,
                                     @RequestParam Long warehouseId,
                                     @RequestParam(required = false) Long locationId,
                                     @RequestParam int quantity,
                                     @RequestParam(required = false) OperationType operationType) {
        return expiryService.suggest(productId, warehouseId, locationId, quantity, operationType);
    }

    @RequiresPermission(WritePermission.INVENTORY_LOT_WRITE)
    @PutMapping("/expiration")
    @PreAuthorize(InventoryAccess.WRITE)
    public Trace expiration(@Valid @RequestBody ExpirationRequest request) {
        return traceabilityService.rescheduleExpiration(request.productId(), request.lotNumber(),
                request.expirationDate());
    }

    public record ExpirationRequest(@NotNull Long productId, @NotBlank String lotNumber, LocalDate expirationDate) {
    }
}
