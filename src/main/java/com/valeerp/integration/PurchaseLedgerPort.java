package com.valeerp.integration;

import java.time.LocalDate;
import java.util.Optional;

/** Consultas y ajustes del libro de inventario ligados a compras. */
public interface PurchaseLedgerPort {

    boolean hasReceipts(Long purchaseOrderId);

    Optional<LocalDate> lastReceiptDate(Long purchaseOrderId);

    LotRef lot(Long lotId, Long productId);

    /** Registra una salida (negativa) o su reverso por devolución a proveedor. */
    void adjustForVendorReturn(Long lotId, int delta, String reason, Long vendorReturnId);

    record LotRef(Long id, Long warehouseId, String lotNumber, int quantity) {
    }
}
