package com.valeerp.procurement;

import com.valeerp.integration.PurchaseStockPort;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.PurchaseOrderDetail;
import com.valeerp.integration.InventoryLookupPort;
import com.valeerp.integration.InventoryLookupPort.WarehouseRef;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.procurement.PurchaseOrderDtos.ReceiptLineRequest;
import com.valeerp.procurement.PurchaseOrderDtos.ReceivePurchaseOrderRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PurchaseReceiptService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final InventoryLookupPort warehouses;
    private final PurchaseStockPort stockPort;
    private final GoodsReceivedPort goodsReceivedPort;
    private final Clock clock;

    public PurchaseReceiptService(PurchaseOrderRepository purchaseOrderRepository,
                                  InventoryLookupPort warehouses,
                                  PurchaseStockPort stockPort,
                                  GoodsReceivedPort goodsReceivedPort,
                                  Clock clock) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.warehouses = warehouses;
        this.stockPort = stockPort;
        this.goodsReceivedPort = goodsReceivedPort;
        this.clock = clock;
    }

    /**
     * Recepción parcial o total. El agregado decide el estado a partir del residual.
     */
    @Transactional
    public PurchaseOrder receive(Long orderId, ReceivePurchaseOrderRequest request) {
        PurchaseOrder order = purchaseOrderRepository.findByIdWithDetailsAndSupplier(orderId)
                .orElseThrow(() -> new DomainException("Orden de compra no encontrada"));
        WarehouseRef warehouse = requireWarehouse(request.warehouseId());
        String receiptReason = buildReceiptReason(order.getId(), request);

        Map<Long, ReceiptTrace> traces = ReceiptTrace.byDetail(request.lines());
        Map<Long, Integer> before = snapshotReceived(order);
        if (request.lines() == null || request.lines().isEmpty()) {
            order.receiveAllResidual();
        } else {
            Map<Long, Integer> quantities = new HashMap<>();
            for (ReceiptLineRequest line : request.lines()) {
                quantities.merge(line.detailId(), line.quantity(), Integer::sum);
            }
            order.receive(quantities);
        }

        LocalDate receivedOn = request.operationDate() != null
                ? request.operationDate()
                : LocalDate.now(clock.withZone(ZoneId.systemDefault()));
        List<GoodsReceived.Line> eventLines = new ArrayList<>();
        for (PurchaseOrderDetail detail : order.getDetails()) {
            int previous = before.getOrDefault(detail.getId(), 0);
            int current = detail.getReceivedQuantity() == null ? 0 : detail.getReceivedQuantity();
            int delta = current - previous;
            if (delta <= 0) {
                continue;
            }
            detail.recordReceiptDate(receivedOn);
            ReceiptTrace trace = traces.getOrDefault(detail.getId(), ReceiptTrace.NONE);
            if (trace.expirationDate() != null && trace.expirationDate().isBefore(receivedOn)) {
                throw new DomainException("El vencimiento de " + detail.getProduct().getName()
                        + " es anterior a la fecha de recepción");
            }
            String lotNumber = stockPort.receive(new PurchaseStockPort.StockReceipt(
                    order.getId(),
                    detail.getProduct().getId(),
                    warehouse.id(),
                    request.internalLocationId(),
                    trace.lotNumber(),
                    trace.expirationDate(),
                    trace.serialNumbers(),
                    delta,
                    detail.getUnitCost(),
                    receiptReason + " línea " + detail.getId()));
            eventLines.add(new GoodsReceived.Line(
                    detail.getProduct().getId(),
                    lotNumber,
                    delta,
                    detail.getUnitCost()));
        }
        if (eventLines.isEmpty()) {
            throw new DomainException("La recepción no aplicó cantidad alguna");
        }
        goodsReceivedPort.publish(new GoodsReceived(
                order.getId(),
                warehouse.id(),
                Instant.now(clock),
                eventLines));
        return purchaseOrderRepository.save(order);
    }

    /**
     * Compatibilidad con el flujo legado: recibe todo el residual en el almacén principal.
     */
    @Transactional
    public PurchaseOrder receive(Long orderId) {
        WarehouseRef warehouse = warehouses.mainWarehouse()
                .orElseThrow(() -> new DomainException("No hay un almacén principal para recibir la mercadería"));
        return receive(orderId, new ReceivePurchaseOrderRequest(warehouse.id(), List.of(), null, null, null, null, null, null, null));
    }

    private WarehouseRef requireWarehouse(Long warehouseId) {
        if (warehouseId == null) {
            throw new DomainException("La recepción exige un almacén");
        }
        return warehouses.warehouse(warehouseId)
                .orElseThrow(() -> new DomainException("El almacén no existe"));
    }

    private Map<Long, Integer> snapshotReceived(PurchaseOrder order) {
        Map<Long, Integer> snapshot = new HashMap<>();
        if (order.getDetails() == null) {
            return snapshot;
        }
        for (PurchaseOrderDetail detail : order.getDetails()) {
            snapshot.put(detail.getId(), detail.getReceivedQuantity() == null ? 0 : detail.getReceivedQuantity());
        }
        return snapshot;
    }

    private String buildReceiptReason(Long orderId, ReceivePurchaseOrderRequest request) {
        StringBuilder reason = new StringBuilder("Recepción OC ").append(orderId);
        if (request.documentType() != null && !request.documentType().isBlank()) {
            reason.append(" ").append(request.documentType().trim());
        }
        String series = request.documentSeries() == null ? "" : request.documentSeries().trim();
        String number = request.documentNumber() == null ? "" : request.documentNumber().trim();
        if (!series.isBlank() || !number.isBlank()) {
            reason.append(" ");
            if (!series.isBlank()) {
                reason.append(series);
            }
            if (!number.isBlank()) {
                if (!series.isBlank()) {
                    reason.append("-");
                }
                reason.append(number);
            }
        }
        return reason.toString();
    }
}
