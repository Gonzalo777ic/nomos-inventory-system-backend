package com.valeerp.catalog.repository;

import com.valeerp.catalog.model.Brand;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BrandRepository extends JpaRepository<Brand, Long> {

    boolean existsByName(String name);
    boolean existsByCode(String code);

    boolean existsByNameAndIdNot(String name, Long id);
    boolean existsByCodeAndIdNot(String code, Long id);

    Optional<Brand> findByName(String name);
    Optional<Brand> findByCode(String code);
}
