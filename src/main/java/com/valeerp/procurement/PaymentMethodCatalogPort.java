package com.valeerp.procurement;

import java.util.List;

/** Puerto hacia los métodos de pago de tesorería. */
public interface PaymentMethodCatalogPort {

    List<PaymentMethodRef> listActive();

    PaymentMethodRef require(Long paymentMethodId);

    record PaymentMethodRef(Long id, String code, String name, String kind, boolean requiresReference) {
    }
}
