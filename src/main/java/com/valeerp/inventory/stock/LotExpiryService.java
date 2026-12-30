package com.valeerp.inventory.stock;

import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.location.InternalLocation;
import com.valeerp.inventory.location.InternalLocationRepository;
import com.valeerp.inventory.service.model.InventoryItem;
import com.valeerp.catalog.model.Product;
import com.valeerp.inventory.service.repository.InventoryItemRepository;
import com.valeerp.inventory.valuation.WeightedAverageLedger;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class LotExpiryService {

    private final InventoryItemRepository itemRepository;
    private final InternalLocationRepository locationRepository;
    private final StockQuantityPolicy quantityPolicy;
    private final FefoAllocationService fefo;
    private final Clock clock;

    public LotExpiryService(InventoryItemRepository itemRepository, InternalLocationRepository locationRepository,
                            StockQuantityPolicy quantityPolicy, FefoAllocationService fefo, Clock clock) {
        this.itemRepository = itemRepository;
        this.locationRepository = locationRepository;
        this.quantityPolicy = quantityPolicy;
        this.fefo = fefo;
        this.clock = clock;
    }

    public enum ExpiryStatus {
        EXPIRED,
        EXPIRING
    }

    @Transactional(readOnly = true)
    public ExpiryReport report(Long warehouseId, Integer days) {
        int horizon = days == null ? quantityPolicy.nearExpiryDays() : days;
        if (horizon < 0) {
            throw new DomainException("El horizonte de días no puede ser negativo");
        }
        LocalDate today = LocalDate.now(clock);
        Map<Long, String> locations = new HashMap<>();
        List<ExpiryRow> rows = new ArrayList<>();
        Map<Currency, Money> totals = new LinkedHashMap<>();
        int expired = 0;
        for (InventoryItem item : itemRepository.findExpiringUntil(today.plusDays(horizon))) {
            if (warehouseId != null && !warehouseId.equals(item.getWarehouse().getId())) {
                continue;
            }
            Product product = item.getProduct();
            Money unit = product.getAverageCost() != null && !product.getAverageCost().isZero()
                    ? product.getAverageCost() : item.getUnitCost();
            Money value = WeightedAverageLedger.valueOf(unit, item.getQuantity());
            totals.merge(value.currency(), value, Money::plus);
            ExpiryStatus status = quantityPolicy.isExpired(item.getExpirationDate(), today)
                    ? ExpiryStatus.EXPIRED : ExpiryStatus.EXPIRING;
            if (status == ExpiryStatus.EXPIRED) {
                expired++;
            }
            rows.add(new ExpiryRow(item.getId(), product.getId(), product.getSku(), product.getName(),
                    item.getWarehouse().getId(), location(locations, item.getInternalLocationId()),
                    item.getLotNumber(), item.getSerialNumber(), item.getExpirationDate(),
                    ChronoUnit.DAYS.between(today, item.getExpirationDate()), item.getQuantity(),
                    item.availableQuantity(), unit, value, status));
        }
        return new ExpiryReport(today, horizon, expired, rows.size() - expired,
                totals.isEmpty() ? List.of(Money.zero(Currency.PEN)) : List.copyOf(totals.values()), rows);
    }

    @Transactional(readOnly = true)
    public List<FefoSuggestion> suggest(Long productId, Long warehouseId, Long locationId, int quantity,
                                        OperationType type) {
        Map<Long, String> locations = new HashMap<>();
        return fefo.allocate(productId, warehouseId, locationId, quantity,
                        type == null ? OperationType.DELIVERY : type, Map.of()).stream()
                .map(allocation -> {
                    InventoryItem quant = allocation.quant();
                    return new FefoSuggestion(quant.getId(), quant.getLotNumber(), quant.getSerialNumber(),
                            quant.getInternalLocationId(), location(locations, quant.getInternalLocationId()),
                            quant.getExpirationDate(), allocation.quantity(), quant.availableQuantity());
                })
                .toList();
    }

    private String location(Map<Long, String> cache, Long id) {
        return cache.computeIfAbsent(id, key -> locationRepository.findById(key)
                .map(InternalLocation::getCode).orElse("#" + key));
    }

    public record ExpiryRow(Long quantId, Long productId, String productSku, String productName, Long warehouseId,
                            String location, String lotNumber, String serialNumber, LocalDate expirationDate,
                            long daysToExpiry, int quantity, int availableQuantity, Money unitCost, Money value,
                            ExpiryStatus status) {
    }

    public record ExpiryReport(LocalDate today, int horizonDays, int expiredCount, int expiringCount,
                               List<Money> totalsByCurrency, List<ExpiryRow> rows) {
    }

    public record FefoSuggestion(Long quantId, String lotNumber, String serialNumber, Long locationId,
                                 String location, LocalDate expirationDate, int quantity, int availableQuantity) {
    }
}
