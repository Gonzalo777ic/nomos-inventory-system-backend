package com.valeerp.catalog.pricing;

import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public final class PriceHistoryDtos {

    private PriceHistoryDtos() {
    }

    public record Entry(
            Long id,
            Long productId,
            String sku,
            String productName,
            MoneyDto previousPrice,
            MoneyDto newPrice,
            PriceChangeSource source,
            String changedBy,
            String changedByName,
            Instant changedAt
    ) {
    }

    public record ChangePriceRequest(@NotNull BigDecimal amount) {
    }
}
