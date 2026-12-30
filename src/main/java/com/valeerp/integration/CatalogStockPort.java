package com.valeerp.integration;

import java.util.Map;

/** Existencias actuales por producto publicadas por Inventario. */
public interface CatalogStockPort {

    Map<Long, Integer> onHandByProduct();

    int onHand(Long productId);
}
