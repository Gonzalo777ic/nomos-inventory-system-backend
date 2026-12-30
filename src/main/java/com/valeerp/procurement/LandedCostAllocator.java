package com.valeerp.procurement;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/** Reparte un importe en proporción a una base; los céntimos sobrantes van a los mayores residuos. */
public final class LandedCostAllocator {

    public record Target(Long productId, String productName, int quantity, Money receivedValue) {
    }

    public record Share(Target target, Money amount) {
    }

    private LandedCostAllocator() {
    }

    public static List<Share> allocate(Money total, List<Target> targets, LandedCostAllocationMethod method) {
        if (targets.isEmpty()) {
            throw new DomainException("La orden no tiene productos recibidos para repartir el costo");
        }
        List<BigDecimal> bases = targets.stream()
                .map(target -> method == LandedCostAllocationMethod.QUANTITY
                        ? BigDecimal.valueOf(target.quantity())
                        : target.receivedValue().amount())
                .toList();
        BigDecimal baseTotal = bases.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (baseTotal.signum() <= 0) {
            throw new DomainException("La base de reparto es cero; usa otro método");
        }
        long cents = total.amount().movePointRight(Money.SCALE).longValueExact();
        long[] shares = new long[targets.size()];
        BigDecimal[] remainders = new BigDecimal[targets.size()];
        long assigned = 0;
        for (int i = 0; i < targets.size(); i++) {
            BigDecimal numerator = BigDecimal.valueOf(cents).multiply(bases.get(i));
            BigDecimal floor = numerator.divide(baseTotal, 0, RoundingMode.FLOOR);
            shares[i] = floor.longValueExact();
            remainders[i] = numerator.subtract(floor.multiply(baseTotal));
            assigned += shares[i];
        }
        List<Integer> order = IntStream.range(0, targets.size()).boxed()
                .sorted(Comparator.comparing((Integer i) -> remainders[i]).reversed())
                .toList();
        for (int k = 0; assigned < cents; k++, assigned++) {
            shares[order.get(k)]++;
        }
        List<Share> result = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            result.add(new Share(targets.get(i),
                    Money.of(BigDecimal.valueOf(shares[i], Money.SCALE), total.currency())));
        }
        return result;
    }
}
