package com.valeerp.procurement;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.procurement.LandedCostDtos.CreateRequest;
import com.valeerp.procurement.LandedCostDtos.Options;
import com.valeerp.procurement.LandedCostDtos.View;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/procurement/landed-costs")
@PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
public class LandedCostController {

    private final LandedCostService service;

    public LandedCostController(LandedCostService service) {
        this.service = service;
    }

    @GetMapping
    public List<View> list(@RequestParam(required = false) Long purchaseOrderId) {
        return service.list(purchaseOrderId);
    }

    @GetMapping("/options")
    public Options options() {
        return service.options();
    }

    @GetMapping("/{id}")
    public View get(@PathVariable Long id) {
        return service.get(id);
    }

    @RequiresPermission(WritePermission.PURCHASE_LANDED_COST_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public View create(@Valid @RequestBody CreateRequest request) {
        return service.create(request);
    }

    @RequiresPermission(WritePermission.PURCHASE_LANDED_COST_WRITE)
    @PostMapping("/{id}/apply")
    public View apply(@PathVariable Long id) {
        return service.apply(id);
    }

    @RequiresPermission(WritePermission.PURCHASE_LANDED_COST_WRITE)
    @PostMapping("/{id}/cancel")
    public View cancel(@PathVariable Long id) {
        return service.cancel(id);
    }
}
