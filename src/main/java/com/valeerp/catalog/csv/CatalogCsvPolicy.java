package com.valeerp.catalog.csv;

import java.math.BigDecimal;

/** Límites del intercambio CSV de productos. */
public final class CatalogCsvPolicy {

    public static final int MAX_CHARS = 2_000_000;
    public static final int MAX_ROWS = 2_000;
    public static final int SKU_MAX = 64;
    public static final int NAME_MAX = 200;
    public static final int BARCODE_MAX = 64;
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");
    public static final String EXPORT_FILE = "catalogo-productos.csv";
    public static final String TEMPLATE_FILE = "plantilla-productos.csv";

    private CatalogCsvPolicy() {
    }
}
