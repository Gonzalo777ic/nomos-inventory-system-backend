package com.valeerp.procurement;

public enum LandedCostKind {
    FREIGHT("Flete"),
    INSURANCE("Seguro"),
    CUSTOMS("Aduanas"),
    HANDLING("Manipuleo"),
    OTHER("Otro");

    private final String label;

    LandedCostKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
