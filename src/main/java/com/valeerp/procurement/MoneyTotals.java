package com.valeerp.procurement;

import com.valeerp.kernel.Money;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Acumula importes por moneda sin mezclarlas. */
final class MoneyTotals {

    private final Map<String, Money> totals = new TreeMap<>();

    void add(Money amount) {
        if (amount != null) {
            totals.merge(amount.currencyCode(), amount, Money::plus);
        }
    }

    List<Money> values() {
        return List.copyOf(totals.values());
    }
}
