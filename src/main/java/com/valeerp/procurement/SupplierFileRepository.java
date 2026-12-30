package com.valeerp.procurement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierFileRepository extends JpaRepository<SupplierFile, Long> {

    List<SupplierFile> findBySupplierIdOrderByIdDesc(Long supplierId);
}
