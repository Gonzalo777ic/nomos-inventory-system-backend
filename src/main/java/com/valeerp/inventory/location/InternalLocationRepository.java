package com.valeerp.inventory.location;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InternalLocationRepository extends JpaRepository<InternalLocation, Long> {

    List<InternalLocation> findByWarehouseIdOrderByLocationTypeAscCodeAsc(Long warehouseId);

    Optional<InternalLocation> findByWarehouseIdAndCode(Long warehouseId, String code);

    Optional<InternalLocation> findByWarehouseIdAndLocationTypeAndDefaultForTypeTrue(
            Long warehouseId, InternalLocationType locationType);

    boolean existsByWarehouseIdAndCode(Long warehouseId, String code);

    boolean existsByWarehouseIdAndCodeAndIdNot(Long warehouseId, String code, Long id);

    long countByWarehouseId(Long warehouseId);

    /** Ubicación por defecto del tipo; adopta una existente antes de crear otra. */
    default Long defaultLocationId(Long warehouseId, InternalLocationType type) {
        Optional<InternalLocation> current = findByWarehouseIdAndLocationTypeAndDefaultForTypeTrue(warehouseId, type);
        if (current.isPresent()) {
            return current.get().getId();
        }
        for (InternalLocation location : findByWarehouseIdOrderByLocationTypeAscCodeAsc(warehouseId)) {
            if (location.getLocationType() == type) {
                location.markDefault();
                return save(location).getId();
            }
        }
        InternalLocation created = InternalLocation.defaultOf(warehouseId, type);
        int suffix = 1;
        while (existsByWarehouseIdAndCode(warehouseId, created.getCode())) {
            created.rename(type.name() + "-" + suffix++, created.getName());
        }
        return save(created).getId();
    }
}
