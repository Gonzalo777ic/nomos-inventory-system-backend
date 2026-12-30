package com.valeerp.production;

import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.model.UnitOfMeasure;
import com.valeerp.integration.InventoryLookupPort;
import com.valeerp.integration.InventoryLookupPort.WarehouseRef;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.catalog.repository.UnitOfMeasureRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.mrp.BillOfMaterials;
import com.valeerp.mrp.BomRepository;
import com.valeerp.mrp.ManufacturingMaterialService;
import com.valeerp.mrp.ManufacturingOrderDtos;
import com.valeerp.mrp.ManufacturingOrderService;
import com.valeerp.mrp.ManufacturingOrderStatus;
import com.valeerp.mrp.MrpPlanningPolicy;
import com.valeerp.production.ProductionOrderDtos.LineQuantityRequest;
import com.valeerp.production.ProductionOrderDtos.LineResponse;
import com.valeerp.production.ProductionOrderDtos.LineWriteRequest;
import com.valeerp.production.ProductionOrderDtos.Response;
import com.valeerp.production.ProductionOrderDtos.WriteRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

/**
 * Traduce la antigua API de órdenes de producción a la orden de fabricación única de MRP.
 */
@Service
public class ProductionOrderService {

    private final ManufacturingOrderService orders;
    private final ManufacturingMaterialService materials;
    private final BomRepository bomRepository;
    private final InventoryLookupPort inventory;
    private final ProductRepository productRepository;
    private final UnitOfMeasureRepository unitOfMeasureRepository;
    private final Clock clock;

    public ProductionOrderService(ManufacturingOrderService orders,
                                  ManufacturingMaterialService materials,
                                  BomRepository bomRepository,
                                  InventoryLookupPort inventory,
                                  ProductRepository productRepository,
                                  UnitOfMeasureRepository unitOfMeasureRepository,
                                  Clock clock) {
        this.orders = orders;
        this.materials = materials;
        this.bomRepository = bomRepository;
        this.inventory = inventory;
        this.productRepository = productRepository;
        this.unitOfMeasureRepository = unitOfMeasureRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Response> list(Long legalEntityId) {
        return orders.list(null, legalEntityId).stream()
                .map(order -> toResponse(order, List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Response get(Long id) {
        return detail(orders.get(id));
    }

    @Transactional
    public Response create(WriteRequest request) {
        if (request.productId() == null || request.quantityPlanned() == null) {
            throw new DomainException(
                    "La orden de fabricación exige productId y quantityPlanned; usa /api/mrp/manufacturing-orders");
        }
        Long bomId = resolveBom(request.productId(), request.bomId());
        Long warehouseId = request.warehouseId() != null ? request.warehouseId()
                : inventory.mainWarehouse(request.legalEntityId())
                .map(WarehouseRef::id)
                .orElseThrow(() -> new DomainException("Indica warehouseId: la empresa no tiene almacén principal"));
        String code = request.code() == null || request.code().isBlank()
                ? MrpPlanningPolicy.LEGACY_ORDER_CODE_PREFIX + clock.millis()
                : request.code();
        return detail(orders.create(new ManufacturingOrderDtos.CreateRequest(
                code, bomId, warehouseId, wholeQuantity(request.quantityPlanned()), null,
                request.observations(), request.legalEntityId(), request.cycle(), request.clientId(),
                request.salesOrderRef())));
    }

    @Transactional
    public Response update(Long id, WriteRequest request) {
        ManufacturingOrderDtos.Response order = orders.get(id);
        if (!request.legalEntityId().equals(order.legalEntityId())) {
            throw new DomainException("La empresa de la orden la determina su almacén");
        }
        return detail(orders.revise(id, new ManufacturingOrderDtos.ReviseRequest(
                order.quantityToProduce(), request.observations(), request.cycle(), request.clientId(),
                order.salesOrderRef())));
    }

    @Transactional
    public Response addLine(Long id, LineWriteRequest request) {
        orders.get(id);
        throw new DomainException("Cada orden de fabricación produce un solo producto; crea otra orden");
    }

    @Transactional
    public Response rewriteLineQuantity(Long id, Long lineId, LineQuantityRequest request) {
        ManufacturingOrderDtos.Response order = requireLine(id, lineId);
        return detail(orders.revise(id, new ManufacturingOrderDtos.ReviseRequest(
                wholeQuantity(request.quantityPlanned()), order.notes(), order.cycle(), order.clientId(),
                order.salesOrderRef())));
    }

    @Transactional
    public Response removeLine(Long id, Long lineId) {
        requireLine(id, lineId);
        throw new DomainException("El producto de una orden de fabricación no se quita; anula la orden");
    }

    @Transactional
    public Response open(Long id) {
        if (orders.get(id).status() == ManufacturingOrderStatus.DRAFT) {
            orders.confirm(id);
        }
        return detail(orders.start(id));
    }

    @Transactional
    public Response finalize(Long id) {
        ManufacturingOrderDtos.Response order = orders.get(id);
        if (order.status() == ManufacturingOrderStatus.IN_PROGRESS && !order.componentsConsumed()) {
            materials.consumePlanned(id);
        }
        return detail(orders.produce(id));
    }

    @Transactional
    public Response cancel(Long id) {
        return detail(orders.cancel(id));
    }

    private Long resolveBom(Long productId, Long bomId) {
        List<BillOfMaterials> active = bomRepository.findActiveByProductId(productId);
        if (bomId != null) {
            return active.stream()
                    .map(BillOfMaterials::getId)
                    .filter(bomId::equals)
                    .findAny()
                    .orElseThrow(() -> new DomainException("La BOM indicada no está activa para ese producto"));
        }
        if (active.isEmpty()) {
            throw new DomainException("El producto no tiene una receta activa");
        }
        if (active.size() > 1) {
            throw new DomainException("El producto tiene varias recetas activas; indica bomId");
        }
        return active.get(0).getId();
    }

    private ManufacturingOrderDtos.Response requireLine(Long id, Long lineId) {
        ManufacturingOrderDtos.Response order = orders.get(id);
        if (!order.id().equals(lineId)) {
            throw new DomainException("La línea no pertenece a la orden");
        }
        return order;
    }

    private static int wholeQuantity(BigDecimal quantity) {
        try {
            return quantity.intValueExact();
        } catch (ArithmeticException ex) {
            throw new DomainException("La cantidad a fabricar debe ser un número entero");
        }
    }

    private Response detail(ManufacturingOrderDtos.Response order) {
        Product product = productRepository.findById(order.productId())
                .orElseThrow(() -> new DomainException("Producto terminado no encontrado"));
        String uomName = product.getUnitOfMeasureId() == null ? null
                : unitOfMeasureRepository.findById(product.getUnitOfMeasureId())
                .map(UnitOfMeasure::getName)
                .orElse(null);
        LineResponse line = new LineResponse(
                order.id(),
                product.getId(),
                product.getSku(),
                product.getName(),
                uomName,
                BigDecimal.valueOf(order.quantityToProduce()),
                BigDecimal.valueOf(order.quantityProduced()),
                order.salesOrderRef());
        return toResponse(order, List.of(line));
    }

    private static Response toResponse(ManufacturingOrderDtos.Response order, List<LineResponse> lines) {
        return new Response(
                order.id(),
                order.legalEntityId(),
                order.cycle(),
                order.cycleLabel(),
                order.clientId(),
                order.notes(),
                order.status().name(),
                order.createdAt(),
                order.startedAt(),
                order.completedAt(),
                order.cancelledAt(),
                lines);
    }
}
