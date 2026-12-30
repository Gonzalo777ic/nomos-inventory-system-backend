package com.valeerp.inventory.service.repository;

import com.valeerp.inventory.service.model.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    List<Branch> findByCompanyIdOrderByCodeAsc(Long companyId);

    List<Branch> findByCompanyIdAndDeletedAtIsNullOrderByCodeAsc(Long companyId);

    Optional<Branch> findByIdAndDeletedAtIsNull(Long id);

    boolean existsByCompanyIdAndCodeAndDeletedAtIsNull(Long companyId, String code);

    boolean existsByCompanyIdAndCodeAndIdNotAndDeletedAtIsNull(Long companyId, String code, Long id);

    Optional<Branch> findByCompanyIdAndCode(Long companyId, String code);

    boolean existsByCompanyIdAndCode(Long companyId, String code);

    boolean existsByCompanyIdAndCodeAndIdNot(Long companyId, String code, Long id);
}
