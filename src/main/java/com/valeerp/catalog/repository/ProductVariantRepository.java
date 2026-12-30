package com.valeerp.catalog.repository;

import com.valeerp.catalog.model.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    @Query("SELECT new com.valeerp.catalog.repository.ProductVariantCount(v.productId, COUNT(v)) "
            + "FROM ProductVariant v WHERE v.productId IN :productIds GROUP BY v.productId")
    List<ProductVariantCount> countByProductIds(@Param("productIds") Collection<Long> productIds);

    List<ProductVariant> findByProductIdOrderBySkuAsc(Long productId);

    Optional<ProductVariant> findBySku(String sku);

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, Long id);

    boolean existsByBarcode(String barcode);

    Optional<ProductVariant> findByBarcode(String barcode);
}
