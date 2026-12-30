package com.valeerp.catalog.browse;

import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import com.valeerp.catalog.CatalogProductDtos.ProductResponse;
import com.valeerp.catalog.model.CostingMethod;

import java.time.Instant;

/** Producto del listado paginado del catálogo, con sus variantes vigentes y su baja. */
public record CatalogPageItem(
        Long id,
        String sku,
        String name,
        String productType,
        String barcode,
        Long brandId,
        Long categoryId,
        Long unitOfMeasureId,
        MoneyDto listPrice,
        Integer minStockThreshold,
        CostingMethod costingMethod,
        MoneyDto standardCost,
        MoneyDto averageCost,
        MoneyDto valuationCost,
        String imageUrl,
        Instant createdAt,
        String createdBy,
        Instant updatedAt,
        String updatedBy,
        long variantCount,
        Instant deletedAt
) {

    static CatalogPageItem of(ProductResponse p, long variantCount, Instant deletedAt) {
        return new CatalogPageItem(p.id(), p.sku(), p.name(), p.productType(), p.barcode(), p.brandId(),
                p.categoryId(), p.unitOfMeasureId(), p.listPrice(), p.minStockThreshold(), p.costingMethod(),
                p.standardCost(), p.averageCost(), p.valuationCost(), p.imageUrl(), p.createdAt(), p.createdBy(),
                p.updatedAt(), p.updatedBy(), variantCount, deletedAt);
    }
}
