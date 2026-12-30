package com.valeerp.procurement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PurchaseRequirementRepository extends JpaRepository<PurchaseRequirement, Long> {

    List<PurchaseRequirement> findByLegalEntityIdOrderByRequestedAtDesc(Long legalEntityId);

    /** Conversiones vigentes: requerimiento no anulado y todavía sin orden vinculada. */
    @Query("""
            SELECT new com.valeerp.procurement.PendingReplenishment(l.reorderRuleId, r.id)
            FROM PurchaseRequirement r JOIN r.lines l
            WHERE l.reorderRuleId IN :ruleIds
              AND r.status <> com.valeerp.procurement.PurchaseRequirementStatus.CANCELLED
              AND NOT EXISTS (
                SELECT o.id FROM PurchaseRequirementOrderLink o
                WHERE o.requirementId = r.id
                  AND o.status = com.valeerp.procurement.RequirementOrderLinkStatus.LINKED
              )
            ORDER BY r.id ASC
            """)
    List<PendingReplenishment> findPendingConversions(@Param("ruleIds") Collection<Long> ruleIds);
}
