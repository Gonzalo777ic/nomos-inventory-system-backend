package com.valeerp.inventory.service.model;

/**
 * Valores de {@code referenceService} del libro. No son URLs ni hardcodes de negocio monetario.
 */
public final class InventoryBookRefs {

    public static final String PICKING = "inventory.picking";
    public static final String CYCLE_COUNT = "inventory.cycle-count";
    public static final String DEMO_SEED = "inventory.demo-seed";
    public static final String WAREHOUSE_TRANSFER = "inventory.warehouse-transfer";
    public static final String MANUFACTURING_ORDER = "MRP_MANUFACTURING_ORDER";
    public static final String PROCUREMENT = "PROCUREMENT";
    public static final String VENDOR_RETURN = "PROCUREMENT_VENDOR_RETURN";
    public static final String LANDED_COST = "PROCUREMENT_LANDED_COST";
    public static final String SALES = "SALES";
    public static final String SALE_RETURNS = "RETURNS";
    public static final String POS = "POS";
    public static final String POS_RETURNS = "POS_RETURNS";

    public static boolean isSaleDocument(String referenceService) {
        return SALES.equals(referenceService) || POS.equals(referenceService);
    }

    /** Documento de venta del que proviene una devolución, o nulo si no es devolución. */
    public static String saleOfReturn(String referenceService) {
        if (SALE_RETURNS.equals(referenceService)) {
            return SALES;
        }
        return POS_RETURNS.equals(referenceService) ? POS : null;
    }

    private InventoryBookRefs() {
    }
}
