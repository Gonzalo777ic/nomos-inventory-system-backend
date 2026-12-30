package com.valeerp.catalog.analysis;

import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Umbrales y cálculo de la clasificación ABC. */
public final class AbcPolicy {

    public enum AbcClass {
        A, B, C
    }

    public record Classification(AbcClass abcClass, BigDecimal sharePercent, BigDecimal cumulativePercent) {
    }

    public static final Currency CURRENCY = Currency.PEN;
    public static final int DEFAULT_DAYS = 90;
    public static final List<Integer> PERIOD_DAYS = List.of(30, 90, 180, 365);
    public static final BigDecimal A_LIMIT = new BigDecimal("80");
    public static final BigDecimal B_LIMIT = new BigDecimal("95");
    public static final int SCALE = 2;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private AbcPolicy() {
    }

    public static int periodDays(Integer requested) {
        if (requested == null) {
            return DEFAULT_DAYS;
        }
        if (!PERIOD_DAYS.contains(requested)) {
            throw new DomainException("Periodo de análisis no soportado: " + requested);
        }
        return requested;
    }

    /** Las ventas se guardan en la hora local del servidor comercial. */
    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZoneId.systemDefault()));
    }

    /** Unidades vendidas entre existencias actuales. Sin stock no hay cociente definido. */
    public static BigDecimal turnover(int unitsSold, int onHand) {
        if (onHand <= 0) {
            return null;
        }
        return BigDecimal.valueOf(Math.max(unitsSold, 0))
                .divide(BigDecimal.valueOf(onHand), SCALE, RoundingMode.HALF_UP);
    }

    /** Para ordenar, un producto agotado con ventas se mide como si quedara una unidad. */
    public static BigDecimal turnoverRank(int unitsSold, int onHand) {
        return turnover(unitsSold, Math.max(onHand, 1));
    }

    /**
     * Clasifica por participación acumulada. Un producto entra en A mientras lo acumulado
     * antes de él no alcance el umbral A, y en B mientras no alcance el umbral B.
     */
    public static Map<Long, Classification> classify(Map<Long, BigDecimal> values) {
        List<Map.Entry<Long, BigDecimal>> ordered = new ArrayList<>(values.entrySet());
        ordered.sort(Comparator.<Map.Entry<Long, BigDecimal>, BigDecimal>comparing(Map.Entry::getValue)
                .reversed().thenComparing(Map.Entry::getKey));
        BigDecimal total = values.values().stream()
                .filter(value -> value.signum() > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<Long, Classification> result = new HashMap<>();
        BigDecimal cumulative = BigDecimal.ZERO;
        for (Map.Entry<Long, BigDecimal> entry : ordered) {
            BigDecimal value = entry.getValue();
            if (value.signum() <= 0) {
                result.put(entry.getKey(), new Classification(AbcClass.C, zero(), percent(cumulative, total)));
                continue;
            }
            BigDecimal before = percent(cumulative, total);
            cumulative = cumulative.add(value);
            AbcClass abcClass = before.compareTo(A_LIMIT) < 0 ? AbcClass.A
                    : before.compareTo(B_LIMIT) < 0 ? AbcClass.B : AbcClass.C;
            result.put(entry.getKey(), new Classification(abcClass, percent(value, total), percent(cumulative, total)));
        }
        return result;
    }

    public static BigDecimal percent(BigDecimal part, BigDecimal total) {
        if (total.signum() <= 0) {
            return zero();
        }
        return part.multiply(HUNDRED).divide(total, SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(SCALE);
    }
}
