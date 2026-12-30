package com.valeerp.catalog.csv;

import com.valeerp.catalog.model.Brand;
import com.valeerp.catalog.model.Category;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.model.ProductVariant;
import com.valeerp.catalog.model.UnitOfMeasure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Instantánea de maestros y códigos usados para validar un archivo. */
final class CatalogCsvContext {

    final MasterIndex brands = new MasterIndex();
    final MasterIndex categories = new MasterIndex();
    final MasterIndex units = new MasterIndex();
    final List<Product> products = new ArrayList<>();
    final Map<String, Product> productsBySku = new HashMap<>();
    final Map<String, Product> productsByBarcode = new HashMap<>();
    final Set<String> variantSkus = new HashSet<>();
    final Set<String> variantBarcodes = new HashSet<>();

    CatalogCsvContext(List<Product> allProducts, List<ProductVariant> variants, List<Brand> allBrands,
                      List<Category> allCategories, List<UnitOfMeasure> allUnits) {
        for (Brand brand : allBrands) {
            brands.add(brand.getId(), brand.getName(), brand.getCode(), brand.isRetired());
        }
        for (Category category : allCategories) {
            categories.add(category.getId(), category.getName(), null, category.isRetired());
        }
        for (UnitOfMeasure unit : allUnits) {
            units.add(unit.getId(), unit.getName(), unit.getAbbreviation(), unit.isRetired());
        }
        for (Product product : allProducts) {
            if (product.isRetired()) {
                continue;
            }
            products.add(product);
            productsBySku.put(product.getSku(), product);
            if (product.getBarcode() != null) {
                productsByBarcode.put(product.getBarcode(), product);
            }
        }
        for (ProductVariant variant : variants) {
            if (variant.isRetired()) {
                continue;
            }
            variantSkus.add(variant.getSku());
            if (variant.getBarcode() != null) {
                variantBarcodes.add(variant.getBarcode());
            }
        }
    }

    static final class MasterIndex {
        private final Map<Long, String> names = new HashMap<>();
        private final Map<String, Long> byName = new HashMap<>();
        private final Map<String, Long> byCode = new HashMap<>();

        void add(Long id, String name, String code, boolean retired) {
            names.put(id, name);
            if (retired) {
                return;
            }
            byName.put(key(name), id);
            if (code != null && !code.isBlank()) {
                byCode.put(key(code), id);
            }
        }

        Long resolve(String value) {
            String key = key(value);
            Long id = byName.get(key);
            return id != null ? id : byCode.get(key);
        }

        String name(Long id) {
            return names.getOrDefault(id, "");
        }

        private static String key(String value) {
            return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        }
    }
}
