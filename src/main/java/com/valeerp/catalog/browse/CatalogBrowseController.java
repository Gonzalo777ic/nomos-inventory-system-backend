package com.valeerp.catalog.browse;

import com.valeerp.catalog.CatalogAccess;
import com.valeerp.catalog.model.ProductType;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Detail;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Filter;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Label;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Option;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Summary;
import com.valeerp.catalog.browse.CatalogBrowseDtos.VariantFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/catalog/browse")
public class CatalogBrowseController {

    private final CatalogBrowseService service;

    public CatalogBrowseController(CatalogBrowseService service) {
        this.service = service;
    }

    @GetMapping("/products")
    @PreAuthorize(CatalogAccess.READERS)
    public List<Summary> list(@RequestParam(defaultValue = "") String search,
                              @RequestParam(required = false) ProductType productType,
                              @RequestParam(required = false) Long brandId,
                              @RequestParam(required = false) Long categoryId,
                              @RequestParam(defaultValue = "ALL") VariantFilter variants,
                              @RequestParam(defaultValue = "false") boolean includeRetired) {
        return service.list(new Filter(search, productType, brandId, categoryId, variants, includeRetired));
    }

    @GetMapping("/products/{id}")
    @PreAuthorize(CatalogAccess.READERS)
    public Detail get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/brands")
    @PreAuthorize(CatalogAccess.READERS)
    public List<Option> brands() {
        return service.brands();
    }

    @GetMapping("/categories")
    @PreAuthorize(CatalogAccess.READERS)
    public List<Option> categories() {
        return service.categories();
    }

    @GetMapping("/labels")
    @PreAuthorize(CatalogAccess.READERS)
    public List<Label> labels() {
        return service.labels();
    }
}
