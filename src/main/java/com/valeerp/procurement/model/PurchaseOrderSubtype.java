package com.valeerp.procurement.model;

public enum PurchaseOrderSubtype {
    OC("OC");

    private final String label;

    PurchaseOrderSubtype(String label) {
        this.label = label;
    }

    public String label() { return label; }
}
