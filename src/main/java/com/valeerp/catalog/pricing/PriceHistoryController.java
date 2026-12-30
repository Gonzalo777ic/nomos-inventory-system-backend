package com.valeerp.catalog.pricing;

import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.catalog.CatalogAccess;
import com.valeerp.catalog.pricing.PriceHistoryDtos.ChangePriceRequest;
import com.valeerp.catalog.pricing.PriceHistoryDtos.Entry;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/catalog/price-history")
public class PriceHistoryController {

    private final PriceHistoryService service;

    public PriceHistoryController(PriceHistoryService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(CatalogAccess.INTERNAL_READERS)
    public List<Entry> recent() {
        return service.recent();
    }

    @GetMapping("/{productId}")
    @PreAuthorize(CatalogAccess.INTERNAL_READERS)
    public List<Entry> ofProduct(@PathVariable Long productId) {
        return service.ofProduct(productId);
    }

    @RequiresPermission(WritePermission.CATALOG_PRICE_WRITE)
    @PutMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(CatalogAccess.ADMIN)
    public void change(@PathVariable Long productId, @Valid @RequestBody ChangePriceRequest request) {
        service.changeListPrice(productId, request.amount());
    }
}
