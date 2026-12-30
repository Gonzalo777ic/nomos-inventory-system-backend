package com.valeerp.inventory.transfer;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.inventory.InventoryAccess;
import com.valeerp.inventory.transfer.WarehouseTransferDtos.CreateRequest;
import com.valeerp.inventory.transfer.WarehouseTransferDtos.ReceiveRequest;
import com.valeerp.inventory.transfer.WarehouseTransferDtos.Response;
import com.valeerp.inventory.transfer.WarehouseTransferDtos.TransitRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/inventory/transfers")
public class WarehouseTransferController {

    private final WarehouseTransferService service;

    public WarehouseTransferController(WarehouseTransferService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(InventoryAccess.READ)
    public List<Response> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    @PreAuthorize(InventoryAccess.READ)
    public Response get(@PathVariable Long id) {
        return service.get(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_TRANSFER_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(InventoryAccess.WRITE)
    public Response create(@Valid @RequestBody CreateRequest request) {
        return service.create(request);
    }

    @RequiresPermission(WritePermission.INVENTORY_TRANSFER_WRITE)
    @PostMapping("/{id}/send")
    @PreAuthorize(InventoryAccess.WRITE)
    public Response send(@PathVariable Long id) {
        return service.send(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_TRANSFER_WRITE)
    @PostMapping("/{id}/in-transit")
    @PreAuthorize(InventoryAccess.WRITE)
    public Response inTransit(@PathVariable Long id, @Valid @RequestBody(required = false) TransitRequest request) {
        return service.markInTransit(id, request == null ? null : request.carrierReference());
    }

    @RequiresPermission(WritePermission.INVENTORY_TRANSFER_WRITE)
    @PostMapping("/{id}/receive")
    @PreAuthorize(InventoryAccess.WRITE)
    public Response receive(@PathVariable Long id, @RequestBody(required = false) ReceiveRequest request) {
        return service.receive(id, request == null ? null : request.destinationLocationId());
    }

    @RequiresPermission(WritePermission.INVENTORY_TRANSFER_WRITE)
    @PostMapping("/{id}/cancel")
    @PreAuthorize(InventoryAccess.WRITE)
    public Response cancel(@PathVariable Long id) {
        return service.cancel(id);
    }
}
