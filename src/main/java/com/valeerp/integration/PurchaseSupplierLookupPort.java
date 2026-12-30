package com.valeerp.integration;

import java.util.Optional;

/** Proveedor de una orden de compra para la trazabilidad de inventario. */
public interface PurchaseSupplierLookupPort {

    Optional<String> supplierNameOf(Long purchaseOrderId);
}
