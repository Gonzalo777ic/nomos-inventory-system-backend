package com.valeerp.catalog;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/integration/catalog/sales")
public class SalesCatalogIntegrationController {

    private static final String DEFAULT_SEARCH_SIZE = "50";

    private final SalesCatalogIntegrationService salesCatalogService;

    public SalesCatalogIntegrationController(SalesCatalogIntegrationService salesCatalogService) {
        this.salesCatalogService = salesCatalogService;
    }

    @GetMapping("/products")
    public List<SalesCatalogIntegrationService.SalesProductOption> search(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = DEFAULT_SEARCH_SIZE) int size) {
        return salesCatalogService.search(search, size);
    }

    @GetMapping("/quotes")
    public List<SalesCatalogIntegrationService.SalesQuote> quotes(
            @RequestParam List<Long> productIds,
            @RequestParam(required = false) Long priceListId,
            @RequestParam(required = false) String priceListCode,
            @RequestParam(required = false) Long partnerId) {
        return salesCatalogService.quote(productIds, priceListId, priceListCode, partnerId);
    }
}
