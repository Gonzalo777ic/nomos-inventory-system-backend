package com.valeerp.catalog.browse;

import com.valeerp.catalog.model.Brand;
import com.valeerp.catalog.model.Category;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.model.ProductVariant;
import com.valeerp.catalog.model.UnitOfMeasure;
import com.valeerp.kernel.company.CompanyContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Lectura de auditoría del catálogo que también alcanza filas dadas de baja. */
@Repository
public class CatalogBrowseRepository {

    private final EntityManager entityManager;

    public CatalogBrowseRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public List<Product> products() {
        return all("SELECT * FROM products WHERE company_id = :companyId ORDER BY sku, id", Product.class);
    }

    public Optional<Product> product(Long id) {
        List<?> rows = scoped("SELECT * FROM products WHERE id = :id AND company_id = :companyId", Product.class)
                .setParameter("id", id)
                .getResultList();
        return rows.isEmpty() ? Optional.empty() : Optional.of(Product.class.cast(rows.get(0)));
    }

    public List<ProductVariant> variants() {
        return all("SELECT * FROM product_variants WHERE company_id = :companyId ORDER BY sku, id",
                ProductVariant.class);
    }

    public List<ProductVariant> variantsOf(Long productId) {
        List<?> rows = scoped("SELECT * FROM product_variants WHERE product_id = :productId "
                        + "AND company_id = :companyId ORDER BY sku, id", ProductVariant.class)
                .setParameter("productId", productId)
                .getResultList();
        return rows.stream().map(ProductVariant.class::cast).toList();
    }

    public List<Brand> brands() {
        return all("SELECT * FROM brands WHERE company_id = :companyId ORDER BY name, id", Brand.class);
    }

    public List<Category> categories() {
        return all("SELECT * FROM categories WHERE company_id = :companyId ORDER BY name, id", Category.class);
    }

    public List<UnitOfMeasure> units() {
        return all("SELECT * FROM unit_of_measures WHERE company_id = :companyId ORDER BY name, id",
                UnitOfMeasure.class);
    }

    private <T> List<T> all(String sql, Class<T> type) {
        List<?> rows = scoped(sql, type).getResultList();
        return rows.stream().map(type::cast).toList();
    }

    private Query scoped(String sql, Class<?> type) {
        return entityManager.createNativeQuery(sql, type).setParameter("companyId", CompanyContext.current());
    }
}
