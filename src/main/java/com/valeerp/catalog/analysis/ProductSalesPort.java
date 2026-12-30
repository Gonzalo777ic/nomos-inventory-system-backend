package com.valeerp.catalog.analysis;

import com.valeerp.kernel.Money;

import java.time.LocalDate;
import java.util.List;

/** Ventas netas por producto publicadas por el contexto comercial. */
public interface ProductSalesPort {

    record ProductSales(Long productId, int units, Money amount) {
    }

    List<ProductSales> netSales(LocalDate from, LocalDate toExclusive);
}
