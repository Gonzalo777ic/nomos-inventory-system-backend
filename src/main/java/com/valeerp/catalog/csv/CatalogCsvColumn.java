package com.valeerp.catalog.csv;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

public enum CatalogCsvColumn {
    SKU("sku", true),
    NAME("nombre", true),
    TYPE("tipo", false),
    BARCODE("codigo_barras", false),
    BRAND("marca", true),
    CATEGORY("categoria", true),
    UNIT("unidad", true),
    LIST_PRICE("precio_lista", true),
    CURRENCY("moneda", false),
    MIN_STOCK("stock_minimo", false),
    COSTING("metodo_costeo", false),
    STANDARD_COST("costo_estandar", false);

    private final String header;
    private final boolean required;

    CatalogCsvColumn(String header, boolean required) {
        this.header = header;
        this.required = required;
    }

    public String header() {
        return header;
    }

    public boolean required() {
        return required;
    }

    public static Optional<CatalogCsvColumn> of(String raw) {
        String normalized = Normalizer.normalize(raw.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace(' ', '_');
        for (CatalogCsvColumn column : values()) {
            if (column.header.equals(normalized)) {
                return Optional.of(column);
            }
        }
        return Optional.empty();
    }
}
