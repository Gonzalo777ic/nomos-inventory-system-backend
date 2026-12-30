package com.valeerp.integration.mrp;

import com.valeerp.kernel.Money;

/**
 * Puerto de salida MRP → libro de inventario. Ver {@code docs/MRP-PORTS.md}.
 * No mutar quants desde el agregado de OF; solo publicar hechos.
 */
public interface InventoryMovementPort {

    /** Prefijo del lote con el que ingresa el producto terminado. */
    String PRODUCTION_LOT_PREFIX = "OF-";

    /** Descuenta el componente y devuelve el coste unitario real, o nulo si no mueve stock. */
    Money publishConsume(ComponentConsumed event);

    void publishProduce(FinishedGoodProduced event);
}
