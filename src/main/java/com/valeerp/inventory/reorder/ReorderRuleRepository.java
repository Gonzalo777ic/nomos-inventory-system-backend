package com.valeerp.inventory.reorder;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReorderRuleRepository extends JpaRepository<ReorderRule, Long> {

    List<ReorderRule> findByWarehouseIdOrderByProductIdAsc(Long warehouseId);

    List<ReorderRule> findByProductIdOrderByWarehouseIdAsc(Long productId);

    Optional<ReorderRule> findByProductIdAndWarehouseId(Long productId, Long warehouseId);

    boolean existsByProductIdAndWarehouseId(Long productId, Long warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ReorderRule r WHERE r.id = :id")
    Optional<ReorderRule> lockById(@Param("id") Long id);
}
