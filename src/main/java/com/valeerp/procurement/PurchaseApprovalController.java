package com.valeerp.procurement;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.procurement.PurchaseApprovalDtos.Inbox;
import com.valeerp.procurement.PurchaseApprovalDtos.LevelRequest;
import com.valeerp.procurement.PurchaseApprovalDtos.LevelView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/procurement/approvals")
public class PurchaseApprovalController {

    private final PurchaseApprovalService service;

    public PurchaseApprovalController(PurchaseApprovalService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
    public Inbox inbox() {
        return service.inbox();
    }

    @RequiresPermission(WritePermission.PURCHASE_APPROVAL_LEVEL_CREATE)
    @PostMapping("/levels")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public LevelView create(@Valid @RequestBody LevelRequest request) {
        return service.createLevel(request);
    }

    @RequiresPermission(WritePermission.PURCHASE_APPROVAL_LEVEL_WRITE)
    @PutMapping("/levels/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public LevelView update(@PathVariable Long id, @Valid @RequestBody LevelRequest request) {
        return service.updateLevel(id, request);
    }

    @RequiresPermission(WritePermission.PURCHASE_APPROVAL_LEVEL_UNLINK)
    @PostMapping("/levels/{id}/retire")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void retire(@PathVariable Long id) {
        service.retireLevel(id);
    }
}
