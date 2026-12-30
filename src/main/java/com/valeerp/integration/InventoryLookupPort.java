package com.valeerp.integration;

import java.util.Optional;

/** Consultas de almacenes y existencias que inventario publica a otros contextos. */
public interface InventoryLookupPort {

    Optional<WarehouseRef> warehouse(Long warehouseId);

    Optional<WarehouseRef> mainWarehouse();

    Optional<WarehouseRef> mainWarehouse(Long companyId);

    /** Crea el almacén principal si la compañía no tiene uno. */
    void ensureMainWarehouse(Long companyId, String code, String name, String address);

    int onHand(Long productId);

    record WarehouseRef(Long id, Long companyId, String locationAddress) {
    }
}
