package com.valeerp.procurement;

import com.valeerp.catalog.model.Category;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.PurchaseOrderDetail;
import com.valeerp.catalog.repository.CategoryRepository;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.procurement.PurchaseReportDtos.Filter;
import com.valeerp.procurement.PurchaseReportDtos.Group;
import com.valeerp.procurement.PurchaseReportDtos.Grouping;
import com.valeerp.procurement.PurchaseReportDtos.Option;
import com.valeerp.procurement.PurchaseReportDtos.PriceVariation;
import com.valeerp.procurement.PurchaseReportDtos.Report;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PurchaseReportService {

    private static final String NO_CATEGORY = "Sin categoría";

    private final PurchaseOrderRepository orders;
    private final CategoryRepository categories;

    public PurchaseReportService(PurchaseOrderRepository orders, CategoryRepository categories) {
        this.orders = orders;
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public Report build(Filter filter) {
        if (filter.from() != null && filter.to() != null && filter.to().isBefore(filter.from())) {
            throw new DomainException("La fecha final no puede ser anterior a la inicial");
        }
        Grouping grouping = filter.grouping() == null ? Grouping.SUPPLIER : filter.grouping();
        Map<Long, String> categoryNames = categories.findAll().stream()
                .collect(Collectors.toMap(Category::getId, Category::getName));

        List<PurchaseOrder> selected = (filter.supplierId() == null
                ? orders.findAllWithSupplierAndDetailsAndProducts()
                : orders.findBySupplierId(filter.supplierId())).stream()
                .filter(order -> ProcurementScopes.isCommitted(order.getStatus()))
                .filter(order -> filter.from() == null || !order.getOrderDate().isBefore(filter.from()))
                .filter(order -> filter.to() == null || !order.getOrderDate().isAfter(filter.to()))
                .sorted(Comparator.comparing(PurchaseOrder::getOrderDate).thenComparing(PurchaseOrder::getId))
                .toList();

        Map<String, GroupAcc> groups = new LinkedHashMap<>();
        Map<String, PriceAcc> prices = new LinkedHashMap<>();
        MoneyTotals totals = new MoneyTotals();
        Set<Long> orderIds = new HashSet<>();
        long quantity = 0;

        for (PurchaseOrder order : selected) {
            for (PurchaseOrderDetail line : order.activeDetails()) {
                Long categoryId = line.getProduct().getCategoryId();
                if (filter.categoryId() != null && !filter.categoryId().equals(categoryId)) {
                    continue;
                }
                String categoryName = categoryId == null ? NO_CATEGORY : categoryNames.getOrDefault(categoryId, NO_CATEGORY);
                Money amount = line.getUnitCost().times(line.getQuantity());
                String currency = amount.currencyCode();
                String key;
                String label;
                switch (grouping) {
                    case CATEGORY -> {
                        key = String.valueOf(categoryId);
                        label = categoryName;
                    }
                    case PERIOD -> {
                        key = YearMonth.from(order.getOrderDate()).toString();
                        label = key;
                    }
                    default -> {
                        key = String.valueOf(order.getSupplier().getId());
                        label = order.getSupplier().getName();
                    }
                }
                String groupKey = key + ":" + currency;
                groups.computeIfAbsent(groupKey, k -> new GroupAcc(k, label, currency))
                        .add(order.getId(), line.getQuantity(), amount);
                Long productId = line.getProduct().getId();
                prices.computeIfAbsent(productId + ":" + currency,
                                k -> new PriceAcc(productId, line.getProduct().getName(), categoryName, line.getUnitCost()))
                        .add(line.getQuantity(), line.getUnitCost());
                totals.add(amount);
                orderIds.add(order.getId());
                quantity += line.getQuantity();
            }
        }

        Map<String, Money> byCurrency = totals.values().stream().collect(Collectors.toMap(Money::currencyCode, m -> m));
        List<Group> groupViews = new ArrayList<>();
        for (GroupAcc acc : groups.values()) {
            Money currencyTotal = byCurrency.get(acc.total.currencyCode());
            BigDecimal share = currencyTotal.isZero() ? null : acc.total.amount().multiply(ProcurementScopes.HUNDRED)
                    .divide(currencyTotal.amount(), Money.SCALE, Money.ROUNDING);
            groupViews.add(new Group(acc.key, acc.label, acc.orders.size(), acc.quantity, acc.total, share));
        }
        groupViews.sort(grouping == Grouping.PERIOD
                ? Comparator.comparing(Group::key)
                : Comparator.comparing((Group g) -> g.total().amount()).reversed());

        List<PriceVariation> variations = prices.values().stream().map(PriceAcc::view)
                .sorted(Comparator.comparing((PriceVariation v) -> v.variationPercent() == null
                        ? BigDecimal.ZERO : v.variationPercent().abs()).reversed())
                .toList();
        List<Option> options = categoryNames.entrySet().stream()
                .map(entry -> new Option(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(Option::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new Report(filter.from(), filter.to(), grouping, orderIds.size(), quantity, totals.values(),
                groupViews, variations, options);
    }

    private static final class GroupAcc {
        private final String key;
        private final String label;
        private final Set<Long> orders = new HashSet<>();
        private long quantity;
        private Money total;

        private GroupAcc(String key, String label, String currency) {
            this.key = key;
            this.label = label;
            this.total = Money.zero(currency);
        }

        private void add(Long orderId, int units, Money amount) {
            orders.add(orderId);
            quantity += units;
            total = total.plus(amount);
        }
    }

    private static final class PriceAcc {
        private final Long productId;
        private final String name;
        private final String category;
        private final Money first;
        private Money last;
        private Money min;
        private Money max;
        private Money weighted;
        private long units;
        private int purchases;

        private PriceAcc(Long productId, String name, String category, Money first) {
            this.productId = productId;
            this.name = name;
            this.category = category;
            this.first = first;
            this.min = first;
            this.max = first;
            this.weighted = Money.zero(first.currency());
        }

        private void add(int quantity, Money price) {
            last = price;
            if (price.isLessThan(min)) min = price;
            if (price.isGreaterThan(max)) max = price;
            weighted = weighted.plus(price.times(quantity));
            units += quantity;
            purchases++;
        }

        private PriceVariation view() {
            Money average = units == 0 ? first
                    : Money.of(weighted.amount().divide(BigDecimal.valueOf(units), Money.SCALE, Money.ROUNDING), first.currency());
            return new PriceVariation(productId, name, category, purchases, first, last, min, max, average,
                    ProcurementScopes.variation(first.amount(), last.amount()));
        }
    }
}
