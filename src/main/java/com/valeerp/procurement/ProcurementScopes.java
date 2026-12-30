package com.valeerp.procurement;

import com.valeerp.procurement.model.OrderStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumSet;
import java.util.Set;

/** Estados y cálculos compartidos por los análisis de compras. */
final class ProcurementScopes {

    static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int PERCENT_SCALE = 2;

    private static final Set<OrderStatus> COMMITTED =
            EnumSet.of(OrderStatus.PENDIENTE, OrderStatus.CONFIRMADO, OrderStatus.PARCIAL, OrderStatus.COMPLETO);
    private static final Set<OrderStatus> FULFILLING =
            EnumSet.of(OrderStatus.CONFIRMADO, OrderStatus.PARCIAL, OrderStatus.COMPLETO);

    private ProcurementScopes() {
    }

    static boolean isCommitted(OrderStatus status) {
        return COMMITTED.contains(status);
    }

    static boolean isFulfilling(OrderStatus status) {
        return FULFILLING.contains(status);
    }

    static BigDecimal percent(long part, long whole) {
        if (whole <= 0) {
            return null;
        }
        return BigDecimal.valueOf(part).multiply(HUNDRED)
                .divide(BigDecimal.valueOf(whole), PERCENT_SCALE, RoundingMode.HALF_UP);
    }

    static BigDecimal variation(BigDecimal from, BigDecimal to) {
        if (from == null || to == null || from.signum() == 0) {
            return null;
        }
        return to.subtract(from).multiply(HUNDRED).divide(from, PERCENT_SCALE, RoundingMode.HALF_UP);
    }
}
