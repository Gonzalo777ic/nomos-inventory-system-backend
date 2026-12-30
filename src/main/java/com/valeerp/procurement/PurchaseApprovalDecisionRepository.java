package com.valeerp.procurement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseApprovalDecisionRepository extends JpaRepository<PurchaseApprovalDecision, Long> {

    List<PurchaseApprovalDecision> findTop50ByOrderByDecidedAtDesc();
}
