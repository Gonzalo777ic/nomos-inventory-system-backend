package com.valeerp.catalog.browse;

import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import com.valeerp.catalog.model.CostingMethod;
import com.valeerp.catalog.model.ProductType;

import java.time.Instant;
import java.util.List;

public final class CatalogBrowseDtos {

    private CatalogBrowseDtos() {
    }

    public enum VariantFilter {
        ALL,
        WITH,
        WITHOUT
    }

    public record Filter(String search, ProductType productType, Long brandId, Long categoryId,
                         VariantFilter variants, boolean includeRetired) {
    }

    public record Option(Long id, String name) {
    }

    public record Summary(
            Long id,
            String sku,
            String name,
            ProductType productType,
            Long brandId,
            String brandName,
            Long categoryId,
            String categoryName,
            Long unitOfMeasureId,
            String unitOfMeasureName,
            MoneyDto listPrice,
            String imageUrl,
            int variantCount,
            Instant deletedAt
    ) {
    }

    public record Attribute(String attributeName, String value) {
    }

    public record Variant(
            Long id,
            Long productId,
            String sku,
            String barcode,
            MoneyDto listPrice,
            List<Attribute> attributes,
            Instant deletedAt
    ) {
    }

    public record Detail(
            Long id,
            String sku,
            String name,
            ProductType productType,
            Long brandId,
            String brandName,
            Long categoryId,
            String categoryName,
            Long unitOfMeasureId,
            String unitOfMeasureName,
            MoneyDto listPrice,
            String imageUrl,
            int variantCount,
            Instant deletedAt,
            String barcode,
            CostingMethod costingMethod,
            String description,
            List<Variant> variants
    ) {
        static Detail of(Summary s, String barcode, CostingMethod costingMethod, List<Variant> variants) {
            return new Detail(s.id(), s.sku(), s.name(), s.productType(), s.brandId(), s.brandName(),
                    s.categoryId(), s.categoryName(), s.unitOfMeasureId(), s.unitOfMeasureName(),
                    s.listPrice(), s.imageUrl(), s.variantCount(), s.deletedAt(),
                    barcode, costingMethod, null, variants);
        }
    }

    public record Label(
            String key,
            Long productId,
            String sku,
            String name,
            String variantLabel,
            String barcode,
            MoneyDto listPrice
    ) {
    }
}
