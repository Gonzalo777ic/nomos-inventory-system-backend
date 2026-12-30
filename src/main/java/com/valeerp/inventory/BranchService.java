package com.valeerp.inventory;

import com.valeerp.inventory.service.model.Branch;
import com.valeerp.inventory.service.model.Warehouse;
import com.valeerp.inventory.service.repository.BranchRepository;
import com.valeerp.inventory.service.repository.WarehouseRepository;
import com.valeerp.inventory.BranchDtos.BranchResponse;
import com.valeerp.inventory.BranchDtos.CreateBranchRequest;
import com.valeerp.inventory.BranchDtos.UpdateBranchRequest;
import com.valeerp.inventory.WarehouseDtos.WarehouseResponse;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class BranchService {

    private final BranchRepository branchRepository;
    private final WarehouseRepository warehouseRepository;
    private final Clock clock;

    public BranchService(BranchRepository branchRepository, WarehouseRepository warehouseRepository, Clock clock) {
        this.branchRepository = branchRepository;
        this.warehouseRepository = warehouseRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<BranchResponse> listByCompany(Long companyId) {
        requireCompanyId(companyId);
        return branchRepository.findByCompanyIdAndDeletedAtIsNullOrderByCodeAsc(companyId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public BranchResponse get(Long id) {
        return toResponse(requireBranch(id));
    }

    @Transactional
    public BranchResponse create(CreateBranchRequest request) {
        requireCompanyId(request.companyId());
        String code = request.code().trim().toUpperCase();
        if (branchRepository.existsByCompanyIdAndCodeAndDeletedAtIsNull(request.companyId(), code)) {
            throw new DomainException("Ya existe una sucursal con código " + code + " en la compañía");
        }
        Branch branch = Branch.open(request.companyId(), code, request.name(), request.address());
        return toResponse(branchRepository.saveAndFlush(branch));
    }

    @Transactional
    public BranchResponse update(Long id, UpdateBranchRequest request) {
        Branch branch = requireBranch(id);
        String code = request.code().trim().toUpperCase();
        if (branchRepository.existsByCompanyIdAndCodeAndIdNotAndDeletedAtIsNull(branch.getCompanyId(), code, id)) {
            throw new DomainException("Ya existe otra sucursal con código " + code + " en la compañía");
        }
        branch.rename(code, request.name(), request.address());
        return toResponse(branchRepository.saveAndFlush(branch));
    }

    @Transactional
    public void retire(Long id) {
        Branch branch = requireBranch(id);
        if (warehouseRepository.existsByBranchIdAndDeletedAtIsNull(id)) {
            throw new DomainException("Desvincula los almacenes de la sucursal antes de darla de baja");
        }
        branch.retire(Actors.current(), Instant.now(clock));
        branchRepository.save(branch);
    }

    @Transactional(readOnly = true)
    public List<WarehouseResponse> warehouses(Long companyId) {
        requireCompanyId(companyId);
        return warehouseRepository.findByCompanyIdAndDeletedAtIsNullOrderByCodeAsc(companyId).stream()
                .map(BranchService::toWarehouse)
                .toList();
    }

    @Transactional
    public WarehouseResponse assignWarehouse(Long warehouseId, Long branchId) {
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .filter(found -> !found.isRetired())
                .orElseThrow(() -> new DomainException("El almacén no existe"));
        if (branchId != null && !requireBranch(branchId).getCompanyId().equals(warehouse.getCompanyId())) {
            throw new DomainException("La sucursal no pertenece a la misma compañía");
        }
        warehouse.assignBranch(branchId);
        return toWarehouse(warehouseRepository.save(warehouse));
    }

    private Branch requireBranch(Long id) {
        return branchRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new DomainException("La sucursal no existe"));
    }

    private void requireCompanyId(Long companyId) {
        if (companyId == null) {
            throw new DomainException("companyId es obligatorio");
        }
    }

    private static WarehouseResponse toWarehouse(Warehouse warehouse) {
        return new WarehouseResponse(warehouse.getId(), warehouse.getCompanyId(), warehouse.getBranchId(),
                warehouse.getCode(), warehouse.getName(), warehouse.getLocationAddress(), warehouse.isMain(),
                warehouse.getCreatedAt(), warehouse.getCreatedBy(), warehouse.getUpdatedAt(), warehouse.getUpdatedBy());
    }

    private BranchResponse toResponse(Branch branch) {
        return new BranchResponse(
                branch.getId(),
                branch.getCompanyId(),
                branch.getCode(),
                branch.getName(),
                branch.getAddress()
        ,
                branch.getCreatedAt(), branch.getCreatedBy(), branch.getUpdatedAt(), branch.getUpdatedBy());
    }
}
