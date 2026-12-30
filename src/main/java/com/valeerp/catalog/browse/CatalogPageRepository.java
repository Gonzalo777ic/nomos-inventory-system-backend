package com.valeerp.catalog.browse;

import com.valeerp.catalog.browse.CatalogBrowseDtos.VariantFilter;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.model.ProductType;
import com.valeerp.kernel.company.CompanyContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Página de productos en SQL nativo para poder incluir los dados de baja. */
@Repository
public class CatalogPageRepository {

    /** Columnas permitidas para ordenar; el orden recibido solo puede usar estos valores. */
    public static final Map<String, String> SORT = Map.ofEntries(
            Map.entry("id", "id"),
            Map.entry("sku", "sku"),
            Map.entry("name", "name"),
            Map.entry("barcode", "barcode"),
            Map.entry("productType", "product_type"),
            Map.entry("listPrice", "price"),
            Map.entry("price", "price"),
            Map.entry("minStockThreshold", "min_stock_threshold"),
            Map.entry("createdAt", "created_at"),
            Map.entry("updatedAt", "updated_at"),
            Map.entry("deletedAt", "deleted_at"));

    private static final String ACTIVE_VARIANTS = "EXISTS (SELECT 1 FROM product_variants v "
            + "WHERE v.product_id = p.id AND v.company_id = p.company_id AND v.deleted_at IS NULL)";

    private final EntityManager entityManager;

    public CatalogPageRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Page<Product> page(Criteria criteria, Pageable pageable) {
        List<String> conditions = new ArrayList<>(List.of("p.company_id = :companyId"));
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("companyId", CompanyContext.current());

        if (!criteria.includeRetired()) {
            conditions.add("p.deleted_at IS NULL");
        }
        equal(conditions, params, "category", criteria.categoryId());
        equal(conditions, params, "brand", criteria.brandId());
        equal(conditions, params, "unit_of_measure", criteria.unitOfMeasureId());
        equal(conditions, params, "product_type", criteria.type() == null ? null : criteria.type().name());
        if (criteria.variants() == VariantFilter.WITH) {
            conditions.add(ACTIVE_VARIANTS);
        } else if (criteria.variants() == VariantFilter.WITHOUT) {
            conditions.add("NOT " + ACTIVE_VARIANTS);
        }
        if (criteria.q() != null && !criteria.q().isBlank()) {
            String escaped = criteria.q().trim().toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");
            conditions.add("(LOWER(p.sku) LIKE :q ESCAPE '!' OR LOWER(p.name) LIKE :q ESCAPE '!' "
                    + "OR LOWER(p.barcode) LIKE :q ESCAPE '!')");
            params.put("q", "%" + escaped + "%");
        }

        String from = " FROM products p WHERE " + String.join(" AND ", conditions);
        long total = ((Number) bind(entityManager.createNativeQuery("SELECT COUNT(*)" + from), params)
                .getSingleResult()).longValue();
        if (total == 0 || pageable.getOffset() >= total) {
            return new PageImpl<>(List.of(), pageable, total);
        }
        String order = pageable.getSort().stream()
                .filter(o -> SORT.containsValue(o.getProperty()))
                .map(o -> "p." + o.getProperty() + (o.isAscending() ? " ASC" : " DESC"))
                .collect(Collectors.joining(", "));
        Query query = bind(entityManager.createNativeQuery("SELECT p.*" + from + " ORDER BY " + order, Product.class),
                params);
        List<?> rows = query.setFirstResult(Math.toIntExact(pageable.getOffset()))
                .setMaxResults(pageable.getPageSize())
                .getResultList();
        return new PageImpl<>(rows.stream().map(Product.class::cast).toList(), pageable, total);
    }

    private static void equal(List<String> conditions, Map<String, Object> params, String column, Object value) {
        if (value != null) {
            conditions.add("p." + column + " = :" + column);
            params.put(column, value);
        }
    }

    private static Query bind(Query query, Map<String, Object> params) {
        params.forEach(query::setParameter);
        return query;
    }

    public record Criteria(String q, Long categoryId, Long brandId, Long unitOfMeasureId, ProductType type,
                           VariantFilter variants, boolean includeRetired) {
    }
}
