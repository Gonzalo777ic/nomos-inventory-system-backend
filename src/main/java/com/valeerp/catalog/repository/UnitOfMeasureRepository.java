package com.valeerp.catalog.repository;

import com.valeerp.catalog.model.UnitOfMeasure;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;


public interface UnitOfMeasureRepository extends JpaRepository<UnitOfMeasure, Long> {


    boolean existsByAbbreviation(String abbreviation);
    Optional<UnitOfMeasure> findByAbbreviation(String abbreviation); 
}
