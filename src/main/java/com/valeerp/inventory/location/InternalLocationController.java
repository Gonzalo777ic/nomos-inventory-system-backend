package com.valeerp.inventory.location;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.inventory.location.InternalLocationDtos.CreateInternalLocationRequest;
import com.valeerp.inventory.location.InternalLocationDtos.InternalLocationResponse;
import com.valeerp.inventory.location.InternalLocationDtos.UpdateInternalLocationRequest;
import com.valeerp.inventory.InventoryAccess;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/inventory/internal-locations")
public class InternalLocationController {

    private final InternalLocationService locationService;

    public InternalLocationController(InternalLocationService locationService) {
        this.locationService = locationService;
    }

    @GetMapping
    @PreAuthorize(InventoryAccess.READ + " or hasAuthority('ROLE_COMPRAS')")
    public List<InternalLocationResponse> list(@RequestParam Long warehouseId) {
        return locationService.listByWarehouse(warehouseId);
    }

    @GetMapping("/{id}")
    @PreAuthorize(InventoryAccess.READ + " or hasAuthority('ROLE_COMPRAS')")
    public InternalLocationResponse get(@PathVariable Long id) {
        return locationService.get(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_LOCATION_CREATE)
    @PostMapping("/defaults")
    @PreAuthorize(InventoryAccess.WRITE)
    public List<InternalLocationResponse> ensureDefaults(@RequestParam Long warehouseId) {
        locationService.ensureDefaultsForWarehouse(warehouseId);
        return locationService.listByWarehouse(warehouseId);
    }

    @RequiresPermission(WritePermission.INVENTORY_LOCATION_CREATE)
    @PostMapping
    @PreAuthorize(InventoryAccess.WRITE)
    @ResponseStatus(HttpStatus.CREATED)
    public InternalLocationResponse create(@Valid @RequestBody CreateInternalLocationRequest request) {
        return locationService.create(request);
    }

    @RequiresPermission(WritePermission.INVENTORY_LOCATION_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize(InventoryAccess.WRITE)
    public InternalLocationResponse update(@PathVariable Long id,
                                           @Valid @RequestBody UpdateInternalLocationRequest request) {
        return locationService.update(id, request);
    }

    @RequiresPermission(WritePermission.INVENTORY_LOCATION_UNLINK)
    @DeleteMapping("/{id}")
    @PreAuthorize(InventoryAccess.WRITE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retire(@PathVariable Long id) {
        locationService.retire(id);
    }
}
