package com.valeerp.mrp;

import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Comparación de coste de materiales planificado frente al real de una OF.
 * El coste real suma consumo y merma al coste vigente en cada registro.
 */
public record ManufacturingCostComparison(
        Money plannedCost,
        Money consumptionCost,
        Money scrapCost,
        Money actualCost,
        Money variance,
        BigDecimal variancePercent,
        Money plannedUnitCost,
        Money actualUnitCost,
        List<LineCost> lines
) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public record LineCost(
            Long componentLineId,
            Money plannedUnitCost,
            Money plannedCost,
            Money consumptionCost,
            Money scrapCost,
            Money actualCost,
            Money variance,
            int quantityVariance
    ) {
    }

    public static ManufacturingCostComparison of(ManufacturingOrder order, Map<Long, Money> fallbackCosts) {
        Money zero = Money.zero(order.getUnitCost().currency());
        List<LineCost> lines = new ArrayList<>();
        Money planned = zero;
        Money consumption = zero;
        Money scrap = zero;
        for (MoComponentLine line : order.getComponentLines()) {
            Money unit = line.getPlannedUnitCost();
            if (unit == null) {
                unit = fallbackCosts.getOrDefault(line.getProductId(), zero);
            }
            Money linePlanned = unit.times(line.getPlannedQuantity());
            Money lineConsumption = zero;
            Money lineScrap = zero;
            int recordedConsumption = 0;
            for (MoMaterialEntry entry : order.getMaterialEntries()) {
                if (!entry.getComponentLineId().equals(line.getId())) {
                    continue;
                }
                if (entry.getKind() == MoMaterialEntryKind.SCRAP) {
                    lineScrap = lineScrap.plus(entry.totalCost());
                } else {
                    lineConsumption = lineConsumption.plus(entry.totalCost());
                    recordedConsumption += entry.getQuantity();
                }
            }
            int legacyConsumption = line.getConsumedQuantity() - recordedConsumption;
            if (legacyConsumption > 0) {
                lineConsumption = lineConsumption.plus(unit.times(legacyConsumption));
            }
            Money lineActual = lineConsumption.plus(lineScrap);
            int used = line.getConsumedQuantity() + line.getScrappedQuantity();
            lines.add(new LineCost(line.getId(), unit, linePlanned, lineConsumption, lineScrap,
                    lineActual, lineActual.minus(linePlanned), used - line.getPlannedQuantity()));
            planned = planned.plus(linePlanned);
            consumption = consumption.plus(lineConsumption);
            scrap = scrap.plus(lineScrap);
        }
        Money actual = consumption.plus(scrap);
        Money variance = actual.minus(planned);
        BigDecimal percent = planned.isZero() ? null
                : variance.amount().multiply(HUNDRED).divide(planned.amount(), Money.SCALE, Money.ROUNDING);
        int producedBasis = order.getQuantityProduced() > 0
                ? order.getQuantityProduced() : order.getQuantityToProduce();
        return new ManufacturingCostComparison(planned, consumption, scrap, actual, variance, percent,
                perUnit(planned, order.getQuantityToProduce()), perUnit(actual, producedBasis),
                List.copyOf(lines));
    }

    private static Money perUnit(Money total, int quantity) {
        return Money.of(total.amount().divide(BigDecimal.valueOf(quantity), Money.SCALE, RoundingMode.HALF_UP),
                total.currency());
    }
}
