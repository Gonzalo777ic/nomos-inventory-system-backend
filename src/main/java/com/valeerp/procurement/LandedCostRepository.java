package com.valeerp.procurement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LandedCostRepository extends JpaRepository<LandedCost, Long> {

    List<LandedCost> findAllByOrderByCostDateDescIdDesc();

    List<LandedCost> findByPurchaseOrderIdOrderByCostDateDescIdDesc(Long purchaseOrderId);
}
