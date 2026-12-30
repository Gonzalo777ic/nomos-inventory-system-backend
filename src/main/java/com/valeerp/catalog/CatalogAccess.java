package com.valeerp.catalog;

/** Expresiones de autorización de las vistas de catálogo del ERP. */
public final class CatalogAccess {

    public static final String READERS =
            "hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_SUPPLIER', 'ROLE_AUDITOR', "
                    + "'ROLE_INVENTORY_MANAGER', 'ROLE_COMPRAS')";
    public static final String INTERNAL_READERS =
            "hasAnyAuthority('ROLE_ADMIN', 'ROLE_VENDOR', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER', 'ROLE_COMPRAS')";
    public static final String ANALYSTS =
            "hasAnyAuthority('ROLE_ADMIN', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')";
    public static final String ADMIN = "hasAuthority('ROLE_ADMIN')";

    private CatalogAccess() {
    }
}
