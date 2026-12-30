package com.valeerp.catalog.repository;

import com.valeerp.catalog.model.ProductAttributeValue;
import com.valeerp.catalog.model.ProductAttributeValue.ProductAttributeValueId;
import com.valeerp.catalog.model.dto.ProductWithAttributeDTO; // Importar la interfaz
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface ProductAttributeValueRepository extends JpaRepository<ProductAttributeValue, ProductAttributeValueId> {

    List<ProductAttributeValue> findByProductId(Long productId);
    List<ProductAttributeValue> findByProductIdAndAttributeId(Long productId, Long attributeId);

    @Query("SELECT p.id as productId, p.name as productName, p.sku as productSku, pav.value as attributeValue " +
            "FROM Product p, ProductAttributeValue pav " +
            "WHERE p.id = pav.productId AND pav.attributeId = :attributeId")
    List<ProductWithAttributeDTO> findProductsByAttributeId(@Param("attributeId") Long attributeId);

    /** La clave es compuesta: volver a asignar el atributo reactiva la fila dada de baja. */
    @Transactional
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE product_attribute_values SET deleted_at = NULL, deleted_by = NULL "
            + "WHERE product_id = :productId AND attribute_id = :attributeId AND company_id = :companyId AND deleted_at IS NOT NULL",
            nativeQuery = true)
    int restoreRetired(@Param("productId") Long productId, @Param("attributeId") Long attributeId, @Param("companyId") Long companyId);
}