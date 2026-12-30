package com.valeerp.procurement;

import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class PurchaseReportDtos {

    private PurchaseReportDtos() {
    }

    public enum Grouping { SUPPLIER, CATEGORY, PERIOD }

    public record Filter(LocalDate from, LocalDate to, Long supplierId, Long categoryId, Grouping grouping) {
    }

    public record Group(String key, String label, int orderCount, long quantity, Money total, BigDecimal sharePercent) {
    }

    public record PriceVariation(Long productId, String productName, String categoryName, int purchases,
                                 Money firstPrice, Money lastPrice, Money minPrice, Money maxPrice,
                                 Money averagePrice, BigDecimal variationPercent) {
    }

    public record Option(Long id, String name) {
    }

    public record Report(LocalDate from, LocalDate to, Grouping grouping, int orderCount, long quantity,
                         List<Money> totals, List<Group> groups, List<PriceVariation> priceVariations,
                         List<Option> categories) {
    }
}
