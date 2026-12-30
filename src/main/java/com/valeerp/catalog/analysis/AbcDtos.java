package com.valeerp.catalog.analysis;

import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import com.valeerp.catalog.analysis.AbcPolicy.AbcClass;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class AbcDtos {

    private AbcDtos() {
    }

    public record Row(
            Long productId,
            String sku,
            String name,
            int unitsSold,
            MoneyDto sales,
            AbcClass salesClass,
            BigDecimal salesSharePercent,
            BigDecimal salesCumulativePercent,
            Integer onHand,
            BigDecimal turnover,
            boolean stockout,
            Integer turnoverPosition,
            AbcClass turnoverClass,
            BigDecimal turnoverCumulativePercent
    ) {
    }

    public record ClassSummary(AbcClass abcClass, int salesProducts, MoneyDto sales, BigDecimal salesPercent,
                               int turnoverProducts) {
    }

    public record Report(
            int days,
            List<Integer> availableDays,
            LocalDate from,
            LocalDate to,
            BigDecimal aLimit,
            BigDecimal bLimit,
            MoneyDto totalSales,
            List<ClassSummary> classes,
            List<Row> rows
    ) {
    }
}
