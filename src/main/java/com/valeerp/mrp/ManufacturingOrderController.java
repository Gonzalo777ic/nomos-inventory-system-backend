package com.valeerp.mrp;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.mrp.ManufacturingOrderDtos.CreateRequest;
import com.valeerp.mrp.ManufacturingOrderDtos.CycleResponse;
import com.valeerp.mrp.ManufacturingOrderDtos.MaterialEntryRequest;
import com.valeerp.mrp.ManufacturingOrderDtos.Response;
import com.valeerp.mrp.ManufacturingOrderDtos.ReviseRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/mrp/manufacturing-orders")
public class ManufacturingOrderController {

    private final ManufacturingOrderService manufacturingOrderService;
    private final ManufacturingMaterialService materialService;

    public ManufacturingOrderController(ManufacturingOrderService manufacturingOrderService,
                                        ManufacturingMaterialService materialService) {
        this.manufacturingOrderService = manufacturingOrderService;
        this.materialService = materialService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')")
    public List<Response> list(@RequestParam(required = false) Long warehouseId,
                               @RequestParam(required = false) Long legalEntityId) {
        return manufacturingOrderService.list(warehouseId, legalEntityId);
    }

    @GetMapping("/cycles")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')")
    public List<CycleResponse> cycles() {
        return manufacturingOrderService.cycles();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')")
    public Response get(@PathVariable Long id) {
        return manufacturingOrderService.get(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_MANUFACTURING_ORDER_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response create(@Valid @RequestBody CreateRequest request) {
        return manufacturingOrderService.create(request);
    }

    @RequiresPermission(WritePermission.INVENTORY_MANUFACTURING_ORDER_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response revise(@PathVariable Long id, @Valid @RequestBody ReviseRequest request) {
        return manufacturingOrderService.revise(id, request);
    }

    @RequiresPermission(WritePermission.INVENTORY_MANUFACTURING_ORDER_WRITE)
    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response confirm(@PathVariable Long id) {
        return manufacturingOrderService.confirm(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_MANUFACTURING_ORDER_WRITE)
    @PostMapping("/{id}/start")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response start(@PathVariable Long id) {
        return manufacturingOrderService.start(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_MANUFACTURING_ORDER_WRITE)
    @PostMapping("/{id}/consume")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response consume(@PathVariable Long id) {
        return materialService.consumePlanned(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_MANUFACTURING_ORDER_WRITE)
    @PostMapping("/{id}/consumptions")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response recordConsumption(@PathVariable Long id, @Valid @RequestBody MaterialEntryRequest request) {
        return materialService.recordConsumption(id, request);
    }

    @RequiresPermission(WritePermission.INVENTORY_MANUFACTURING_ORDER_WRITE)
    @PostMapping("/{id}/scraps")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response recordScrap(@PathVariable Long id, @Valid @RequestBody MaterialEntryRequest request) {
        return materialService.recordScrap(id, request);
    }

    @RequiresPermission(WritePermission.INVENTORY_MANUFACTURING_ORDER_WRITE)
    @PostMapping("/{id}/produce")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response produce(@PathVariable Long id) {
        return manufacturingOrderService.produce(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_MANUFACTURING_ORDER_WRITE)
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response cancel(@PathVariable Long id) {
        return manufacturingOrderService.cancel(id);
    }
}
