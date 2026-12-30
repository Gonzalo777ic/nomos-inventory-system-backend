package com.valeerp.catalog;

import com.valeerp.catalog.CatalogPricingIntegrationService.PricedProduct;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Contrato interno de catálogo para Ventas: precio aplicable y coste de valoración. */
@Service
public class SalesCatalogIntegrationService {

    private static final int MAX_SEARCH_SIZE = 100;

    private final ProductRepository productRepository;
    private final CatalogPricingIntegrationService pricingService;

    public SalesCatalogIntegrationService(ProductRepository productRepository,
                                          CatalogPricingIntegrationService pricingService) {
        this.productRepository = productRepository;
        this.pricingService = pricingService;
    }

    @Transactional(readOnly = true)
    public List<SalesProductOption> search(String search, int size) {
        String term = search == null ? "" : search.trim();
        int bounded = Math.min(Math.max(size, 1), MAX_SEARCH_SIZE);
        return productRepository.search(term, PageRequest.of(0, bounded)).stream()
                .map(product -> {
                    Money price = product.getListPrice();
                    return new SalesProductOption(product.getId(), product.getSku(), product.getName(),
                            price == null ? null : price.amount(),
                            price == null ? null : price.currencyCode());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SalesQuote> quote(List<Long> productIds, Long priceListId, String priceListCode, Long partnerId) {
        return pricingService.quote(productIds, priceListId, priceListCode, partnerId).stream()
                .map(this::withCost)
                .toList();
    }

    private SalesQuote withCost(PricedProduct priced) {
        Product product = productRepository.findById(priced.id())
                .orElseThrow(() -> new DomainException("El producto " + priced.id() + " no está en el catálogo"));
        Money valuation = product.getCostingMethod() == null ? null : product.valuationCost();
        // La política de coste devuelve cero cuando el producto no tiene coste registrado.
        Money cost = valuation == null || valuation.amount().signum() <= 0 ? null : valuation;
        return new SalesQuote(priced.id(), priced.name(), priced.price(), priced.currency(),
                cost == null ? null : cost.amount(), cost == null ? null : cost.currencyCode());
    }

    public record SalesProductOption(Long id, String sku, String name, BigDecimal price, String currency) {
    }

    public record SalesQuote(Long id, String name, BigDecimal price, String currency,
                             BigDecimal cost, String costCurrency) {
    }
}
