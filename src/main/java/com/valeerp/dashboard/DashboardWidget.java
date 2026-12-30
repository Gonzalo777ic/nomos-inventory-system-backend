package com.valeerp.dashboard;

import java.util.Locale;
import java.util.Optional;

/** Indicadores del tablero que calcula inventario. */
public enum DashboardWidget {
    STOCK_LOW,
    STOCK_VALUE;

    /** Vacío para indicadores que pertenecen a otros servicios. */
    public static Optional<DashboardWidget> find(String raw) {
        String code = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        for (DashboardWidget widget : values()) {
            if (widget.name().equals(code)) {
                return Optional.of(widget);
            }
        }
        return Optional.empty();
    }
}
