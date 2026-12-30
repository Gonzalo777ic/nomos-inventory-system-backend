package com.valeerp.inventory.service.repository;

import com.valeerp.inventory.service.model.InventoryMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;


@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long>, JpaSpecificationExecutor<InventoryMovement> {

    
    List<InventoryMovement> findByProductIdOrderByMovementDateDesc(Long productId);

    List<InventoryMovement> findByReferenceServiceAndReferenceId(String referenceService, Long referenceId);

    
    List<InventoryMovement> findByReferenceIdAndReferenceService(Long referenceId, String referenceService);

    @Query("""
            SELECT m FROM InventoryMovement m LEFT JOIN FETCH m.inventoryItem
            WHERE m.product.id = :productId
            ORDER BY m.movementDate ASC, m.id ASC
            """)
    List<InventoryMovement> findLedgerByProduct(@Param("productId") Long productId);

    @Query("""
            SELECT m FROM InventoryMovement m LEFT JOIN FETCH m.inventoryItem JOIN FETCH m.product
            ORDER BY m.movementDate ASC, m.id ASC
            """)
    List<InventoryMovement> findWholeLedger();

    Optional<InventoryMovement> findTopByProductIdOrderByMovementDateDescIdDesc(Long productId);

    @Query("""
            SELECT SUM(m.quantityChange) FROM InventoryMovement m
            WHERE m.product.id = :productId AND m.operationType <> :excluded
            """)
    Long sumHeldQuantity(@Param("productId") Long productId,
                         @Param("excluded") com.valeerp.inventory.OperationType excluded);

    List<InventoryMovement> findByStockLotIdOrderByMovementDateAscIdAsc(Long stockLotId);

    List<InventoryMovement> findByStockSerialIdOrderByMovementDateAscIdAsc(Long stockSerialId);
}
