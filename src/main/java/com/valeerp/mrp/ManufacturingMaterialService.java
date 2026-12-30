package com.valeerp.mrp;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.Money;
import com.valeerp.mrp.ManufacturingOrderDtos.MaterialEntryRequest;
import com.valeerp.mrp.ManufacturingOrderDtos.Response;
import com.valeerp.integration.mrp.ComponentConsumed;
import com.valeerp.integration.mrp.InventoryMovementPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

/**
 * Registro de consumo real y merma. Cada salida de material publica {@link ComponentConsumed}.
 */
@Service
public class ManufacturingMaterialService {

    private final ManufacturingOrderRepository orderRepository;
    private final ManufacturingOrderService orderService;
    private final ManufacturingOrderMapper mapper;
    private final InventoryMovementPort inventoryMovementPort;
    private final Clock clock;

    public ManufacturingMaterialService(ManufacturingOrderRepository orderRepository,
                                        ManufacturingOrderService orderService,
                                        ManufacturingOrderMapper mapper,
                                        InventoryMovementPort inventoryMovementPort,
                                        Clock clock) {
        this.orderRepository = orderRepository;
        this.orderService = orderService;
        this.mapper = mapper;
        this.inventoryMovementPort = inventoryMovementPort;
        this.clock = clock;
    }

    @Transactional
    public Response consumePlanned(Long id) {
        ManufacturingOrder order = orderService.requireWithLines(id);
        Map<Long, Money> costs = mapper.componentCosts(order);
        order.adoptMissingPlannedCosts(costs);
        Instant when = Instant.now(clock);
        for (MoComponentLine line : order.pendingConsumption()) {
            Money cost = issue(order, line, line.getPlannedQuantity(), false, costs.get(line.getProductId()), when);
            order.recordConsumption(line.getId(), line.getPlannedQuantity(), cost, null, Actors.current(), when);
        }
        return mapper.toResponse(orderRepository.saveAndFlush(order));
    }

    @Transactional
    public Response recordConsumption(Long id, MaterialEntryRequest request) {
        return record(id, request, false);
    }

    @Transactional
    public Response recordScrap(Long id, MaterialEntryRequest request) {
        return record(id, request, true);
    }

    private Response record(Long id, MaterialEntryRequest request, boolean scrap) {
        ManufacturingOrder order = orderService.requireWithLines(id);
        MoComponentLine line = order.requireLine(request.componentLineId());
        Map<Long, Money> costs = mapper.componentCosts(order);
        order.adoptMissingPlannedCosts(costs);
        Instant when = Instant.now(clock);
        Money cost = issue(order, line, request.quantity(), scrap, costs.get(line.getProductId()), when);
        if (scrap) {
            order.recordScrap(line.getId(), request.quantity(), cost, request.reason(), Actors.current(), when);
        } else {
            order.recordConsumption(line.getId(), request.quantity(), cost, request.reason(), Actors.current(), when);
        }
        return mapper.toResponse(orderRepository.saveAndFlush(order));
    }

    /** Cualquier rechazo posterior del agregado revierte también esta salida en la misma transacción. */
    private Money issue(ManufacturingOrder order, MoComponentLine line, int quantity, boolean scrap,
                        Money fallback, Instant when) {
        if (quantity <= 0) {
            return fallback;
        }
        Money stockCost = inventoryMovementPort.publishConsume(new ComponentConsumed(
                order.getId(),
                order.getCode(),
                order.getWarehouseId(),
                line.getProductId(),
                quantity,
                scrap,
                when
        ));
        return stockCost == null || stockCost.isZero() ? fallback : stockCost;
    }
}
