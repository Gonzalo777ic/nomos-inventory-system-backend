package com.valeerp.kernel;

/** Rutas existentes del frontend del ERP usadas en búsquedas, notificaciones y tablero. */
public final class ErpLinks {

    public static final String PURCHASE_APPROVALS = "/compras/aprobaciones";
    public static final String VENDOR_BILLS = "/compras/facturas-proveedor";
    public static final String SUPPLIERS = "/suppliers";
    public static final String ALERTS = "/alerts";
    public static final String EXPIRING_LOTS = "/inventory/expiring-lots";

    private ErpLinks() {
    }

    public static String product(Long id) {
        return "/catalog/" + id;
    }

    public static String supplierProfile(Long id) {
        return "/compras/proveedores/" + id;
    }

    public static String purchaseOrder(Long id) {
        return "/compras/ordenes?edit=" + id;
    }
}
