package com.valeerp.dashboard;

import com.valeerp.dashboard.DashboardDtos.Item;
import com.valeerp.dashboard.DashboardDtos.Kpis;
import com.valeerp.dashboard.DashboardDtos.Point;
import com.valeerp.dashboard.DashboardDtos.Widget;
import com.valeerp.inventory.service.model.Warehouse;
import com.valeerp.inventory.service.repository.WarehouseRepository;
import com.valeerp.inventory.stock.StockAlertDtos.LowStockSnapshot;
import com.valeerp.inventory.stock.StockAlertService;
import com.valeerp.inventory.valuation.InventoryValuationMode;
import com.valeerp.inventory.valuation.InventoryValuationService;
import com.valeerp.inventory.valuation.InventoryValuationService.ValuationLine;
import com.valeerp.inventory.valuation.InventoryValuationService.ValuationSnapshot;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.ErpLinks;
import com.valeerp.kernel.Money;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class DashboardKpiService {

    private static final String TRANSIT_LABEL = "En tránsito";

    private final StockAlertService alerts;
    private final InventoryValuationService valuation;
    private final WarehouseRepository warehouses;
    private final Currency currency;
    private final int topItems;

    public DashboardKpiService(StockAlertService alerts, InventoryValuationService valuation,
                               WarehouseRepository warehouses,
                               @Value("${valeerp.currency}") String currency,
                               @Value("${valeerp.dashboard.top-items}") int topItems) {
        this.alerts = alerts;
        this.valuation = valuation;
        this.warehouses = warehouses;
        this.currency = Currency.of(currency);
        this.topItems = topItems;
    }

    @Transactional(readOnly = true)
    public Kpis kpis(List<String> requested) {
        List<DashboardWidget> widgets = requested == null || requested.isEmpty()
                ? List.of(DashboardWidget.values())
                : requested.stream().map(DashboardWidget::find).flatMap(Optional::stream).distinct().toList();
        return new Kpis(widgets.stream().map(this::compute).toList());
    }

    private Widget compute(DashboardWidget widget) {
        return switch (widget) {
            case STOCK_LOW -> stockLow();
            case STOCK_VALUE -> stockValue();
        };
    }

    private Widget stockLow() {
        List<LowStockSnapshot> low = alerts.calculateLowStock();
        Map<String, Long> byLevel = new LinkedHashMap<>();
        low.forEach(snapshot -> byLevel.merge(snapshot.level(), 1L, Long::sum));
        List<Point> series = byLevel.entrySet().stream()
                .map(entry -> new Point(entry.getKey(), BigDecimal.valueOf(entry.getValue())))
                .toList();
        List<Item> items = low.stream()
                .sorted(Comparator.comparingInt(LowStockSnapshot::deficit).reversed()
                        .thenComparing(LowStockSnapshot::productId))
                .limit(topItems)
                .map(snapshot -> new Item(snapshot.productId(), snapshot.productName(),
                        BigDecimal.valueOf(snapshot.currentStock()), ErpLinks.product(snapshot.productId())))
                .toList();
        return new Widget(DashboardWidget.STOCK_LOW, BigDecimal.valueOf(low.size()), null, low.size(), series, items);
    }

    private Widget stockValue() {
        ValuationSnapshot snapshot = valuation.snapshot(InventoryValuationMode.PERPETUAL, null, null);
        Money total = snapshot.totalsByCurrency().stream()
                .filter(money -> money.currency().equals(currency))
                .findFirst()
                .orElse(snapshot.totalValue());
        Map<Long, String> names = new HashMap<>();
        for (Warehouse warehouse : warehouses.findAll()) {
            names.put(warehouse.getId(), warehouse.getName());
        }
        Map<String, Money> byWarehouse = new LinkedHashMap<>();
        Map<Long, Item> byProduct = new LinkedHashMap<>();
        for (ValuationLine line : snapshot.lines()) {
            if (!line.lineValue().currency().equals(total.currency())) {
                continue;
            }
            String label = line.inTransit() || line.warehouseId() == null
                    ? TRANSIT_LABEL
                    : names.getOrDefault(line.warehouseId(), "#" + line.warehouseId());
            byWarehouse.merge(label, line.lineValue(), Money::plus);
            byProduct.merge(line.productId(), new Item(line.productId(), line.productName(),
                            line.lineValue().amount(), ErpLinks.product(line.productId())),
                    (a, b) -> new Item(a.id(), a.label(), a.value().add(b.value()), a.link()));
        }
        List<Point> series = byWarehouse.entrySet().stream()
                .map(entry -> new Point(entry.getKey(), entry.getValue().amount()))
                .sorted(Comparator.comparing(Point::value).reversed())
                .toList();
        List<Item> items = byProduct.values().stream()
                .sorted(Comparator.comparing(Item::value).reversed().thenComparing(Item::id))
                .limit(topItems)
                .toList();
        return new Widget(DashboardWidget.STOCK_VALUE, total.amount(), total.currencyCode(), byProduct.size(),
                series, items);
    }
}
