package com.valeerp.procurement;

public enum LandedCostAllocationMethod {
    VALUE("Por valor recibido"),
    QUANTITY("Por cantidad recibida");

    private final String label;

    LandedCostAllocationMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
