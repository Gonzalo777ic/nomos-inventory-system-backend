package com.valeerp.catalog.csv;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.catalog.CatalogAccess;
import com.valeerp.catalog.csv.CatalogCsvDtos.CsvFile;
import com.valeerp.catalog.csv.CatalogCsvDtos.CsvRequest;
import com.valeerp.catalog.csv.CatalogCsvDtos.Format;
import com.valeerp.catalog.csv.CatalogCsvDtos.ImportResult;
import com.valeerp.catalog.csv.CatalogCsvDtos.Preview;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalog/csv")
public class CatalogCsvController {

    private final CatalogCsvService service;

    public CatalogCsvController(CatalogCsvService service) {
        this.service = service;
    }

    @GetMapping("/format")
    @PreAuthorize(CatalogAccess.INTERNAL_READERS)
    public Format format() {
        return service.format();
    }

    @GetMapping("/template")
    @PreAuthorize(CatalogAccess.INTERNAL_READERS)
    public CsvFile template() {
        return service.template();
    }

    @GetMapping("/export")
    @PreAuthorize(CatalogAccess.INTERNAL_READERS)
    public CsvFile export() {
        return service.export();
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_WRITE)
    @PostMapping("/preview")
    @PreAuthorize(CatalogAccess.ADMIN)
    public Preview preview(@Valid @RequestBody CsvRequest request) {
        return service.preview(request.content());
    }

    @RequiresPermission(WritePermission.CATALOG_PRODUCT_WRITE)
    @PostMapping("/import")
    @PreAuthorize(CatalogAccess.ADMIN)
    public ImportResult importRows(@Valid @RequestBody CsvRequest request) {
        return service.importRows(request.content());
    }
}
