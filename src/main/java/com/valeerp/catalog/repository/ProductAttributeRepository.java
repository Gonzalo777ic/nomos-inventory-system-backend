package com.valeerp.catalog.repository;

import com.valeerp.catalog.model.ProductAttribute;
import org.springframework.data.jpa.repository.JpaRepository;


public interface ProductAttributeRepository extends JpaRepository<ProductAttribute, Long> {

    boolean existsByName(String name);
}
