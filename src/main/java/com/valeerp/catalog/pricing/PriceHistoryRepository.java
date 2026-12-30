package com.valeerp.catalog.pricing;

import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.List;

/** Historial de solo anexado. */
public interface PriceHistoryRepository extends Repository<PriceHistoryEntry, Long> {

    PriceHistoryEntry save(PriceHistoryEntry entry);

    List<PriceHistoryEntry> findByProductIdOrderByChangedAtDescIdDesc(Long productId);

    List<PriceHistoryEntry> findAllByOrderByChangedAtDescIdDesc(Pageable pageable);
}
