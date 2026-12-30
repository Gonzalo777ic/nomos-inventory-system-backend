package com.valeerp.catalog;

import com.valeerp.catalog.CatalogPricingIntegrationService.PricedProduct;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/integration/catalog")
public class CatalogPricingIntegrationController {

    private final CatalogPricingIntegrationService pricingService;

    public CatalogPricingIntegrationController(CatalogPricingIntegrationService pricingService) {
        this.pricingService = pricingService;
    }

    @GetMapping("/prices")
    public List<PricedProduct> prices(@RequestParam List<Long> productIds,
                                      @RequestParam(required = false) Long priceListId,
                                      @RequestParam(required = false) String priceListCode,
                                      @RequestParam(required = false) Long partnerId) {
        return pricingService.quote(productIds, priceListId, priceListCode, partnerId);
    }
}
