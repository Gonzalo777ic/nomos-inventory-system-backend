package com.valeerp.procurement;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.procurement.SupplierProfileDtos.FileRequest;
import com.valeerp.procurement.SupplierProfileDtos.FileView;
import com.valeerp.procurement.SupplierProfileDtos.Profile;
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

@RestController
@RequestMapping("/api/procurement/suppliers/{supplierId}")
@PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_COMPRAS')")
public class SupplierProfileController {

    private final SupplierProfileService service;

    public SupplierProfileController(SupplierProfileService service) {
        this.service = service;
    }

    @GetMapping("/profile")
    public Profile profile(@PathVariable Long supplierId) {
        return service.profile(supplierId);
    }

    @RequiresPermission(WritePermission.PURCHASE_SUPPLIER_FILE_CREATE)
    @PostMapping("/files")
    @ResponseStatus(HttpStatus.CREATED)
    public FileView addFile(@PathVariable Long supplierId, @Valid @RequestBody FileRequest request) {
        return service.addFile(supplierId, request);
    }

    @RequiresPermission(WritePermission.PURCHASE_SUPPLIER_FILE_UNLINK)
    @PostMapping("/files/{fileId}/retire")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retireFile(@PathVariable Long supplierId, @PathVariable Long fileId) {
        service.retireFile(supplierId, fileId);
    }
}
