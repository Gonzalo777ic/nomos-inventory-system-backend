package com.valeerp.procurement;

import com.valeerp.integration.PurchaseStockPort;
import com.valeerp.procurement.model.OrderStatus;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.PurchaseOrderDetail;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.procurement.LandedCostAllocator.Target;
import com.valeerp.procurement.LandedCostDtos.AllocationView;
import com.valeerp.procurement.LandedCostDtos.ChargeRequest;
import com.valeerp.procurement.LandedCostDtos.ChargeView;
import com.valeerp.procurement.LandedCostDtos.CreateRequest;
import com.valeerp.procurement.LandedCostDtos.Option;
import com.valeerp.procurement.LandedCostDtos.Options;
import com.valeerp.procurement.LandedCostDtos.View;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class LandedCostService {

    private final LandedCostRepository costs;
    private final PurchaseOrderRepository orders;
    private final PurchaseStockPort stock;
    private final Clock clock;

    public LandedCostService(LandedCostRepository costs, PurchaseOrderRepository orders,
                             PurchaseStockPort stock, Clock clock) {
        this.costs = costs;
        this.orders = orders;
        this.stock = stock;
        this.clock = clock;
    }

    public Options options() {
        return new Options(
                Arrays.stream(LandedCostKind.values()).map(kind -> new Option(kind.name(), kind.label())).toList(),
                Arrays.stream(LandedCostAllocationMethod.values())
                        .map(method -> new Option(method.name(), method.label())).toList());
    }

    @Transactional(readOnly = true)
    public List<View> list(Long purchaseOrderId) {
        List<LandedCost> found = purchaseOrderId == null
                ? costs.findAllByOrderByCostDateDescIdDesc()
                : costs.findByPurchaseOrderIdOrderByCostDateDescIdDesc(purchaseOrderId);
        return found.stream().map(cost -> view(cost, requireOrder(cost.getPurchaseOrderId()))).toList();
    }

    @Transactional(readOnly = true)
    public View get(Long id) {
        LandedCost cost = require(id);
        return view(cost, requireOrder(cost.getPurchaseOrderId()));
    }

    @Transactional
    public View create(CreateRequest request) {
        PurchaseOrder order = requireReceivedOrder(request.purchaseOrderId());
        LandedCost cost = LandedCost.draft(order.getId(), request.reference(), request.costDate(),
                request.allocationMethod(), order.getTotalAmount().currencyCode());
        for (ChargeRequest charge : request.charges()) {
            cost.addCharge(charge.kind(), charge.description(), charge.amount());
        }
        cost.plan(targets(order));
        return view(costs.save(cost), order);
    }

    @Transactional
    public View apply(Long id) {
        LandedCost cost = require(id);
        PurchaseOrder order = requireReceivedOrder(cost.getPurchaseOrderId());
        cost.apply(targets(order), stock, Actors.current(), Instant.now(clock));
        return view(costs.save(cost), order);
    }

    @Transactional
    public View cancel(Long id) {
        LandedCost cost = require(id);
        cost.cancel(stock, Actors.current(), Instant.now(clock));
        return view(costs.save(cost), requireOrder(cost.getPurchaseOrderId()));
    }

    private static List<Target> targets(PurchaseOrder order) {
        Map<Long, Target> byProduct = new LinkedHashMap<>();
        for (PurchaseOrderDetail line : order.activeDetails()) {
            int received = line.getReceivedQuantity() == null ? 0 : line.getReceivedQuantity();
            if (received <= 0) {
                continue;
            }
            Target target = new Target(line.getProduct().getId(), line.getProduct().getName(), received,
                    line.getUnitCost().times(received));
            byProduct.merge(target.productId(), target, (a, b) -> new Target(a.productId(), a.productName(),
                    a.quantity() + b.quantity(), a.receivedValue().plus(b.receivedValue())));
        }
        return List.copyOf(byProduct.values());
    }

    private View view(LandedCost cost, PurchaseOrder order) {
        List<AllocationView> allocations;
        if (cost.getStatus() == LandedCostStatus.DRAFT) {
            allocations = cost.plan(targets(order)).stream()
                    .map(share -> new AllocationView(share.target().productId(), share.target().productName(),
                            share.target().quantity(), share.target().receivedValue(), share.amount(),
                            LandedCostAllocation.landedUnitCost(share.target().receivedValue(), share.amount(),
                                    share.target().quantity()),
                            null, null, null))
                    .toList();
        } else {
            allocations = cost.getAllocations().stream()
                    .map(a -> new AllocationView(a.getProductId(), a.getProductName(), a.getReceivedQuantity(),
                            a.getReceivedValue(), a.getAllocated(),
                            LandedCostAllocation.landedUnitCost(a.getReceivedValue(), a.getAllocated(), a.getReceivedQuantity()),
                            a.getCapitalized(), a.getAverageBefore(), a.getAverageAfter()))
                    .toList();
        }
        Money capitalized = Money.zero(cost.getTotal().currency());
        for (LandedCostAllocation allocation : cost.getAllocations()) {
            capitalized = capitalized.plus(allocation.getCapitalized());
        }
        return new View(cost.getId(), cost.getPurchaseOrderId(),
                order.getSupplier() == null ? null : order.getSupplier().getName(),
                cost.getReference(), cost.getCostDate(), cost.getAllocationMethod(),
                cost.getAllocationMethod().label(), cost.getStatus(), cost.getTotal(), capitalized,
                cost.getAppliedAt(),
                cost.getCharges().stream().map(c -> new ChargeView(c.getId(), c.getKind(), c.getKind().label(),
                        c.getDescription(), c.getAmount())).toList(),
                allocations);
    }

    private LandedCost require(Long id) {
        return costs.findById(id).orElseThrow(() -> new DomainException("Costo de adquisición no encontrado"));
    }

    private PurchaseOrder requireOrder(Long id) {
        return orders.findByIdWithDetailsAndSupplier(id)
                .orElseThrow(() -> new DomainException("Orden de compra no encontrada"));
    }

    private PurchaseOrder requireReceivedOrder(Long id) {
        PurchaseOrder order = requireOrder(id);
        if (order.getStatus() != OrderStatus.PARCIAL && order.getStatus() != OrderStatus.COMPLETO) {
            throw new DomainException("Los costos de adquisición se registran sobre una orden recibida");
        }
        return order;
    }
}
