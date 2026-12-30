package com.valeerp.inventory.valuation;

/** Modos de lectura de la valoración por coste promedio ponderado. */
public enum InventoryValuationMode {
    /** Valor a una fecha de corte, reconstruido desde el libro de movimientos. */
    PERIODIC,
    /** Valor vigente del stock en mano y en tránsito. */
    PERPETUAL
}
