package com.valeerp.procurement;

public enum SupplierFileKind {
    CONTRACT("Contrato"),
    TAX_RECORD("Ficha RUC"),
    CERTIFICATE("Certificado"),
    BANK_ACCOUNT("Cuenta bancaria"),
    OTHER("Otro");

    private final String label;

    SupplierFileKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
