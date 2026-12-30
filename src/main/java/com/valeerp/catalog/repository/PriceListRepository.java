package com.valeerp.catalog.repository;

import com.valeerp.catalog.model.PriceList;
import com.valeerp.catalog.model.PriceListKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PriceListRepository extends JpaRepository<PriceList, Long> {

    Optional<PriceList> findByCode(String code);

    boolean existsByCode(String code);

    Optional<PriceList> findFirstByKindOrderByIdAsc(PriceListKind kind);
}
