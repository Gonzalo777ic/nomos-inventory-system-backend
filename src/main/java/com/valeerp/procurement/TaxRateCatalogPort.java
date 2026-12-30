package com.valeerp.procurement;

import java.math.BigDecimal;
import java.util.List;

/** Lectura del catálogo de tasas de impuesto vigente. */
public interface TaxRateCatalogPort {

    List<TaxRateRef> listActive();

    TaxRateRef require(Long taxRateId);

    /** {@code rate} es una fracción decimal (0.18). */
    record TaxRateRef(Long id, String name, String kind, BigDecimal rate) {
    }
}
