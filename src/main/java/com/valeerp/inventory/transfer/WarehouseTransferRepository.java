package com.valeerp.inventory.transfer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface WarehouseTransferRepository extends JpaRepository<WarehouseTransfer, Long> {

    boolean existsByCode(String code);

    List<WarehouseTransfer> findAllByOrderByIdDesc();

    List<WarehouseTransfer> findByStatusIn(Collection<WarehouseTransferStatus> statuses);
}
