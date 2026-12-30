package com.valeerp.inventory;

import com.valeerp.inventory.BranchDtos.BranchResponse;
import com.valeerp.kernel.company.CompanyContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Permite a otros contextos validar una referencia a sucursal. */
@RestController
@RequestMapping("/api/integration/branches")
public class BranchIntegrationController {

    private final BranchService branchService;

    public BranchIntegrationController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    public List<BranchResponse> list() {
        return branchService.listByCompany(CompanyContext.current());
    }

    @GetMapping("/{id}")
    public BranchResponse get(@PathVariable Long id) {
        return branchService.get(id);
    }
}
