package com.valeerp.catalog.repository;

import com.valeerp.catalog.model.PriceRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PriceRuleRepository extends JpaRepository<PriceRule, Long> {

    List<PriceRule> findByPriceListIdOrderByPriorityAscIdAsc(Long priceListId);
}
