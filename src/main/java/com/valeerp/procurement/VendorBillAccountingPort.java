package com.valeerp.procurement;

/** Publica hacia contabilidad los hechos de una factura de proveedor. */
public interface VendorBillAccountingPort {

    /**
     * @return referencia del asiento solicitado
     */
    String proposeEntry(VendorBill bill);

    void cancelEntry(VendorBill bill);

    void recordPayment(VendorBill bill);
}
