package com.valeerp.procurement;

/** Roles que pueden resolver un nivel de aprobación de compras. */
public enum PurchaseApproverRole {
    ROLE_COMPRAS("Compras"),
    ROLE_ADMIN("Administración");

    private final String label;

    PurchaseApproverRole(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
