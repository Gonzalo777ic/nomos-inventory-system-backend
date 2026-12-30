package com.valeerp.inventory;

/** Expresiones de autorización compartidas por los controladores de inventario. */
public final class InventoryAccess {

    public static final String READ =
            "hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER', 'ROLE_AUDITOR')";
    public static final String WRITE =
            "hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_INVENTORY_MANAGER')";

    private InventoryAccess() {
    }
}
