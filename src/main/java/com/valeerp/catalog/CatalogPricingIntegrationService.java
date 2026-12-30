package com.valeerp.catalog;

import com.valeerp.catalog.CatalogQueryService.CatalogProduct;
import com.valeerp.catalog.PriceListDtos.ResolvePriceRequest;
import com.valeerp.catalog.PriceListDtos.ResolvedPriceResponse;
import com.valeerp.catalog.model.PriceList;
import com.valeerp.catalog.repository.PriceListRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Cotiza productos para otros servicios aplicando una lista de precios si está disponible. */
@Service
public class CatalogPricingIntegrationService {

    private static final String PRODUCT_SOURCE = "PRODUCT_LIST_PRICE";

    private final CatalogQueryService catalogQueryService;
    private final PriceListService priceListService;
    private final PriceListRepository priceListRepository;

    public CatalogPricingIntegrationService(CatalogQueryService catalogQueryService,
                                            PriceListService priceListService,
                                            PriceListRepository priceListRepository) {
        this.catalogQueryService = catalogQueryService;
        this.priceListService = priceListService;
        this.priceListRepository = priceListRepository;
    }

    @Transactional(readOnly = true)
    public List<PricedProduct> quote(List<Long> productIds, Long priceListId, String priceListCode, Long partnerId) {
        Optional<PriceList> list = findList(priceListId, priceListCode);
        return productIds.stream().distinct().map(id -> price(id, list, partnerId)).toList();
    }

    private PricedProduct price(Long productId, Optional<PriceList> list, Long partnerId) {
        CatalogProduct product = catalogQueryService.get(productId);
        if (list.isEmpty() || product.price() == null) {
            return new PricedProduct(product.id(), product.name(), product.price(), product.currency(), null, PRODUCT_SOURCE);
        }
        ResolvedPriceResponse resolved = priceListService.resolve(
                new ResolvePriceRequest(productId, null, partnerId, list.get().getId(), null));
        ProductCatalogDtos.MoneyView money = resolved.price();
        return new PricedProduct(
                product.id(),
                product.name(),
                money == null ? null : money.amount(),
                money == null ? null : money.currency(),
                resolved.priceListId(),
                resolved.source()
        );
    }

    private Optional<PriceList> findList(Long priceListId, String priceListCode) {
        Optional<PriceList> byId = priceListId == null ? Optional.empty() : priceListRepository.findById(priceListId);
        if (byId.isPresent() || priceListCode == null || priceListCode.isBlank()) {
            return byId;
        }
        return priceListRepository.findByCode(priceListCode.trim().toUpperCase());
    }

    public record PricedProduct(Long id, String name, BigDecimal price, String currency,
                                Long priceListId, String source) {
    }
}
