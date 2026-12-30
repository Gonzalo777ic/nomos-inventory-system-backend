package com.valeerp.mrp;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.mrp.BomDtos.CreateRequest;
import com.valeerp.mrp.BomDtos.ExplosionRequest;
import com.valeerp.mrp.BomDtos.ExplosionResponse;
import com.valeerp.mrp.BomDtos.Response;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/mrp/boms")
public class BomController {

    private final BomService bomService;

    public BomController(BomService bomService) {
        this.bomService = bomService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')")
    public List<Response> list(@RequestParam(required = false) Long productId) {
        if (productId == null) {
            return bomService.listAll();
        }
        return bomService.listByProduct(productId);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')")
    public Response get(@PathVariable Long id) {
        return bomService.get(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_BOM_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response create(@Valid @RequestBody CreateRequest request) {
        return bomService.create(request);
    }

    @RequiresPermission(WritePermission.INVENTORY_BOM_WRITE)
    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response activate(@PathVariable Long id) {
        return bomService.activate(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_BOM_WRITE)
    @PostMapping("/{id}/archive")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')")
    public Response archive(@PathVariable Long id) {
        return bomService.archive(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_BOM_READ)
    @PostMapping("/{id}/explode")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')")
    public ExplosionResponse explode(@PathVariable Long id, @Valid @RequestBody ExplosionRequest request) {
        return bomService.explode(id, request.finishedQuantity());
    }

    @RequiresPermission(WritePermission.INVENTORY_BOM_UNLINK)
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void retire(@PathVariable Long id) {
        bomService.retire(id);
    }
}
