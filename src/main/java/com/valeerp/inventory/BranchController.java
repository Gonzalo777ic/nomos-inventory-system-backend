package com.valeerp.inventory;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.inventory.BranchDtos.AssignBranchRequest;
import com.valeerp.inventory.BranchDtos.BranchResponse;
import com.valeerp.inventory.WarehouseDtos.WarehouseResponse;
import com.valeerp.inventory.BranchDtos.CreateBranchRequest;
import com.valeerp.inventory.BranchDtos.UpdateBranchRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/inventory/branches")
public class BranchController {

    private final BranchService branchService;

    public BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER', 'ROLE_AUDITOR')")
    public List<BranchResponse> list(@RequestParam Long companyId) {
        return branchService.listByCompany(companyId);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER', 'ROLE_AUDITOR')")
    public BranchResponse get(@PathVariable Long id) {
        return branchService.get(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_BRANCH_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public BranchResponse create(@Valid @RequestBody CreateBranchRequest request) {
        return branchService.create(request);
    }

    @RequiresPermission(WritePermission.INVENTORY_BRANCH_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public BranchResponse update(@PathVariable Long id, @Valid @RequestBody UpdateBranchRequest request) {
        return branchService.update(id, request);
    }

    @GetMapping("/warehouses")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public List<WarehouseResponse> warehouses(@RequestParam Long companyId) {
        return branchService.warehouses(companyId);
    }

    @RequiresPermission(WritePermission.INVENTORY_WAREHOUSE_WRITE)
    @PutMapping("/warehouses/{warehouseId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public WarehouseResponse assignWarehouse(@PathVariable Long warehouseId, @RequestBody AssignBranchRequest request) {
        return branchService.assignWarehouse(warehouseId, request.branchId());
    }

    @RequiresPermission(WritePermission.INVENTORY_BRANCH_UNLINK)
    @PostMapping("/{id}/retire")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void retireBranch(@PathVariable Long id) {
        branchService.retire(id);
    }

    @RequiresPermission(WritePermission.INVENTORY_BRANCH_UNLINK)
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void retire(@PathVariable Long id) {
        branchService.retire(id);
    }
}
