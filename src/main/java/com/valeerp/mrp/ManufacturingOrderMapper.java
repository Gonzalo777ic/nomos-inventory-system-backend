package com.valeerp.mrp;

import com.valeerp.catalog.model.Product;
import com.valeerp.integration.InventoryLookupPort;
import com.valeerp.integration.InventoryLookupPort.WarehouseRef;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.mrp.ManufacturingOrderDtos.ComponentLineResponse;
import com.valeerp.mrp.ManufacturingOrderDtos.MaterialEntryResponse;
import com.valeerp.mrp.ManufacturingOrderDtos.Response;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
class ManufacturingOrderMapper {

    private final ProductRepository productRepository;
    private final InventoryLookupPort inventory;

    ManufacturingOrderMapper(ProductRepository productRepository, InventoryLookupPort inventory) {
        this.productRepository = productRepository;
        this.inventory = inventory;
    }

    Long legalEntityOf(ManufacturingOrder order) {
        Long legalEntityId = order.getContext().getLegalEntityId();
        if (legalEntityId != null) {
            return legalEntityId;
        }
        return inventory.warehouse(order.getWarehouseId())
                .map(WarehouseRef::companyId)
                .orElse(null);
    }

    Map<Long, Money> componentCosts(Collection<Long> productIds) {
        Map<Long, Money> costs = new HashMap<>();
        for (Product product : productRepository.findAllById(productIds)) {
            costs.put(product.getId(), product.valuationCost());
        }
        for (Long productId : productIds) {
            if (!costs.containsKey(productId)) {
                throw new DomainException("Componente no encontrado: " + productId);
            }
        }
        return costs;
    }

    Map<Long, Money> componentCosts(ManufacturingOrder order) {
        return componentCosts(order.getComponentLines().stream().map(MoComponentLine::getProductId).toList());
    }

    Response toResponse(ManufacturingOrder order) {
        List<ComponentLineResponse> components = order.getComponentLines().stream()
                .map(line -> new ComponentLineResponse(
                        line.getId(),
                        line.getProductId(),
                        line.getPlannedQuantity(),
                        line.getConsumedQuantity(),
                        line.getScrappedQuantity(),
                        line.isConsumed()
                ))
                .toList();
        List<MaterialEntryResponse> entries = order.getMaterialEntries().stream()
                .map(entry -> new MaterialEntryResponse(
                        entry.getId(),
                        entry.getComponentLineId(),
                        entry.getProductId(),
                        entry.getKind(),
                        entry.getQuantity(),
                        entry.getUnitCost(),
                        entry.totalCost(),
                        entry.getReason(),
                        entry.getRecordedAt(),
                        entry.getRecordedBy()
                ))
                .toList();
        ManufacturingContext context = order.getContext();
        ProductionCycle cycle = context.getCycle();
        ManufacturingOrderStatus status = order.getStatus();
        boolean cancellable = status != ManufacturingOrderStatus.DONE
                && status != ManufacturingOrderStatus.CANCELLED
                && !order.hasMaterialUsage();
        ManufacturingCostComparison comparison = order.getComponentLines().isEmpty()
                ? null
                : ManufacturingCostComparison.of(order, fallbackCosts(order));
        return new Response(
                order.getId(),
                order.getCode(),
                order.getBomId(),
                order.getProductId(),
                order.getWarehouseId(),
                order.getQuantityToProduce(),
                order.getQuantityProduced(),
                status,
                order.getUnitCost(),
                order.getNotes(),
                order.getConfirmedAt(),
                order.getStartedAt(),
                order.getCompletedAt(),
                components,
                legalEntityOf(order),
                cycle == null ? null : cycle.number(),
                cycle == null ? null : cycle.label(),
                context.getClientId(),
                context.getSalesOrderRef(),
                order.getCreatedAt(),
                order.getCancelledAt(),
                cancellable,
                order.componentsFullyConsumed(),
                entries,
                comparison
        );
    }

    private Map<Long, Money> fallbackCosts(ManufacturingOrder order) {
        List<Long> missing = order.getComponentLines().stream()
                .filter(line -> line.getPlannedUnitCost() == null)
                .map(MoComponentLine::getProductId)
                .toList();
        Map<Long, Money> costs = new HashMap<>();
        if (missing.isEmpty()) {
            return costs;
        }
        for (Product product : productRepository.findAllById(missing)) {
            Money cost = product.valuationCost();
            if (cost.currency().equals(order.getUnitCost().currency())) {
                costs.put(product.getId(), cost);
            }
        }
        return costs;
    }
}
