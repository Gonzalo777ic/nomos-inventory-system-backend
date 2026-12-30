package com.valeerp.procurement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PurchaseApprovalLevelRepository extends JpaRepository<PurchaseApprovalLevel, Long> {

    @Query(value = "SELECT COUNT(*) FROM purchase_approval_levels WHERE company_id = ?1", nativeQuery = true)
    long countIncludingRetired(Long companyId);
}
