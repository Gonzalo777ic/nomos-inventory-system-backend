package com.valeerp.procurement.repository;

import com.valeerp.procurement.model.ProductSupplier;
import com.valeerp.procurement.model.ProductSupplier.ProductSupplierId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;


public interface ProductSupplierRepository extends JpaRepository<ProductSupplier, ProductSupplierId> {

    
    List<ProductSupplier> findByProductId(Long productId);

    

    List<ProductSupplier> findByProductIdAndIsPreferred(Long productId, Boolean isPreferred);

    /** La clave es compuesta: volver a vincular el par reactiva la fila dada de baja. */
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE product_suppliers SET deleted_at = NULL, deleted_by = NULL "
            + "WHERE product_id = :productId AND supplier_id = :supplierId AND company_id = :companyId AND deleted_at IS NOT NULL",
            nativeQuery = true)
    int restoreRetired(@Param("productId") Long productId, @Param("supplierId") Long supplierId, @Param("companyId") Long companyId);
}
