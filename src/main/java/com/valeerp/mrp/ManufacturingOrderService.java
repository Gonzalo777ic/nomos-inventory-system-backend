package com.valeerp.mrp;

import com.valeerp.catalog.model.Product;
import com.valeerp.integration.InventoryLookupPort;
import com.valeerp.integration.InventoryLookupPort.WarehouseRef;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.mrp.BillOfMaterials.TheoreticalNeed;
import com.valeerp.mrp.ManufacturingOrderDtos.CreateRequest;
import com.valeerp.mrp.ManufacturingOrderDtos.CycleResponse;
import com.valeerp.mrp.ManufacturingOrderDtos.Response;
import com.valeerp.mrp.ManufacturingOrderDtos.ReviseRequest;
import com.valeerp.integration.mrp.FinishedGoodProduced;
import com.valeerp.integration.mrp.InventoryMovementPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * Casos de uso de OF. Produce publica un hecho vía {@link InventoryMovementPort}.
 */
@Service
public class ManufacturingOrderService {

    private final ManufacturingOrderRepository orderRepository;
    private final BomService bomService;
    private final ProductRepository productRepository;
    private final InventoryLookupPort inventory;
    private final InventoryMovementPort inventoryMovementPort;
    private final ManufacturingOrderMapper mapper;
    private final Clock clock;

    public ManufacturingOrderService(ManufacturingOrderRepository orderRepository,
                                     BomService bomService,
                                     ProductRepository productRepository,
                                     InventoryLookupPort inventory,
                                     InventoryMovementPort inventoryMovementPort,
                                     ManufacturingOrderMapper mapper,
                                     Clock clock) {
        this.orderRepository = orderRepository;
        this.bomService = bomService;
        this.productRepository = productRepository;
        this.inventory = inventory;
        this.inventoryMovementPort = inventoryMovementPort;
        this.mapper = mapper;
        this.clock = clock;
    }

    public List<CycleResponse> cycles() {
        return Arrays.stream(ProductionCycle.values())
                .map(cycle -> new CycleResponse(cycle.number(), cycle.label()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Response> list(Long warehouseId, Long legalEntityId) {
        List<ManufacturingOrder> orders = warehouseId == null
                ? orderRepository.findAllByOrderByIdDesc()
                : orderRepository.findByWarehouseIdOrderByIdDesc(warehouseId);
        return orders.stream()
                .filter(order -> legalEntityId == null
                        || legalEntityId.equals(mapper.legalEntityOf(order)))
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Response get(Long id) {
        return mapper.toResponse(requireWithLines(id));
    }

    @Transactional
    public Response create(CreateRequest request) {
        WarehouseRef warehouse = inventory.warehouse(request.warehouseId())
                .orElseThrow(() -> new DomainException("Almacén no encontrado"));
        Long legalEntityId = warehouse.companyId();
        if (request.legalEntityId() != null && !request.legalEntityId().equals(legalEntityId)) {
            throw new DomainException("El almacén no pertenece a la empresa indicada");
        }
        BillOfMaterials bom = bomService.requireWithLines(request.bomId());
        if (bom.getStatus() != BomStatus.ACTIVE) {
            throw new DomainException("La OF exige una BOM activa");
        }
        String code = request.code().trim().toUpperCase();
        if (orderRepository.existsByCode(code)) {
            throw new DomainException("Ya existe una OF con código " + code);
        }
        Product product = productRepository.findById(bom.getProductId())
                .orElseThrow(() -> new DomainException("Producto terminado no encontrado"));
        Money unitCost = request.unitCost() == null ? product.valuationCost() : request.unitCost();
        ManufacturingContext context = ManufacturingContext.of(
                legalEntityId, request.cycle(), request.clientId(), request.salesOrderRef());
        ManufacturingOrder order = ManufacturingOrder.draft(
                code,
                bom.getId(),
                bom.getProductId(),
                request.warehouseId(),
                request.quantityToProduce(),
                unitCost,
                request.notes(),
                context,
                Instant.now(clock)
        );
        return mapper.toResponse(orderRepository.save(order));
    }

    @Transactional
    public Response revise(Long id, ReviseRequest request) {
        ManufacturingOrder order = requireWithLines(id);
        order.reviseDraft(request.quantityToProduce(), request.notes(), ManufacturingContext.of(
                mapper.legalEntityOf(order), request.cycle(), request.clientId(), request.salesOrderRef()));
        return mapper.toResponse(orderRepository.save(order));
    }

    @Transactional
    public Response confirm(Long id) {
        ManufacturingOrder order = requireWithLines(id);
        List<TheoreticalNeed> theoretical = bomService.theoreticalLeaves(
                order.getBomId(), order.getQuantityToProduce());
        order.confirm(theoretical,
                mapper.componentCosts(theoretical.stream().map(TheoreticalNeed::componentProductId).toList()),
                Instant.now(clock));
        return mapper.toResponse(orderRepository.saveAndFlush(order));
    }

    @Transactional
    public Response start(Long id) {
        ManufacturingOrder order = requireWithLines(id);
        order.start(Instant.now(clock));
        return mapper.toResponse(orderRepository.save(order));
    }

    /**
     * Producción del terminado → {@link FinishedGoodProduced}, valorizada al coste real de materiales.
     */
    @Transactional
    public Response produce(Long id) {
        ManufacturingOrder order = requireWithLines(id);
        Instant occurredAt = Instant.now(clock);
        order.produceFinished(occurredAt);
        Money actualUnitCost = ManufacturingCostComparison.of(order, mapper.componentCosts(order)).actualUnitCost();
        inventoryMovementPort.publishProduce(new FinishedGoodProduced(
                order.getId(),
                order.getCode(),
                order.getWarehouseId(),
                order.getProductId(),
                order.getQuantityProduced(),
                actualUnitCost.isZero() ? order.getUnitCost() : actualUnitCost,
                occurredAt
        ));
        return mapper.toResponse(orderRepository.save(order));
    }

    @Transactional
    public Response cancel(Long id) {
        ManufacturingOrder order = requireWithLines(id);
        order.cancel(Instant.now(clock));
        return mapper.toResponse(orderRepository.save(order));
    }

    ManufacturingOrder requireWithLines(Long id) {
        return orderRepository.findByIdWithLines(id)
                .orElseThrow(() -> new DomainException("Orden de fabricación no encontrada"));
    }
}
