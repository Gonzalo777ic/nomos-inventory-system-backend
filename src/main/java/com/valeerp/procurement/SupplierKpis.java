package com.valeerp.procurement;

import com.valeerp.procurement.model.OrderStatus;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.PurchaseOrderDetail;
import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Indicadores del proveedor sobre órdenes confirmadas o recibidas.
 * Puntualidad: líneas recibidas completas hasta la fecha prometida, más líneas vencidas sin completar.
 */
public record SupplierKpis(
        int evaluatedOrders,
        int onTimeLines,
        int lateLines,
        BigDecimal onTimePercent,
        long orderedQuantity,
        long receivedQuantity,
        BigDecimal fulfillmentPercent,
        int returnCount,
        long returnedQuantity,
        BigDecimal returnPercent,
        List<Money> returnedAmount
) {

    public static SupplierKpis compute(List<PurchaseOrder> orders, List<VendorReturn> returns,
                                       Map<Long, LocalDate> legacyReceiptDates, LocalDate today) {
        int evaluated = 0;
        int onTime = 0;
        int late = 0;
        long ordered = 0;
        long received = 0;
        for (PurchaseOrder order : orders) {
            if (!ProcurementScopes.isFulfilling(order.getStatus())) {
                continue;
            }
            evaluated++;
            for (PurchaseOrderDetail line : order.activeDetails()) {
                int quantity = line.getQuantity() == null ? 0 : line.getQuantity();
                int got = line.getReceivedQuantity() == null ? 0 : line.getReceivedQuantity();
                ordered += quantity;
                received += got;
                LocalDate due = line.getPromisedDeliveryDate() != null ? line.getPromisedDeliveryDate() : order.getDeliveryDate();
                if (due == null) {
                    continue;
                }
                if (got >= quantity || order.getStatus() == OrderStatus.COMPLETO) {
                    LocalDate arrived = line.getLastReceivedOn() != null ? line.getLastReceivedOn() : legacyReceiptDates.get(order.getId());
                    if (arrived == null) {
                        continue;
                    }
                    if (arrived.isAfter(due)) {
                        late++;
                    } else {
                        onTime++;
                    }
                } else if (today.isAfter(due)) {
                    late++;
                }
            }
        }

        int returnCount = 0;
        long returned = 0;
        MoneyTotals returnedAmount = new MoneyTotals();
        for (VendorReturn vendorReturn : returns) {
            if (!vendorReturn.isConfirmed()) {
                continue;
            }
            returnCount++;
            for (VendorReturnLine line : vendorReturn.getLines()) {
                returned += line.getQuantity();
                returnedAmount.add(line.getUnitCost().times(line.getQuantity()));
            }
        }
        return new SupplierKpis(evaluated, onTime, late, ProcurementScopes.percent(onTime, onTime + late),
                ordered, received, ProcurementScopes.percent(received, ordered),
                returnCount, returned, ProcurementScopes.percent(returned, received), returnedAmount.values());
    }
}
