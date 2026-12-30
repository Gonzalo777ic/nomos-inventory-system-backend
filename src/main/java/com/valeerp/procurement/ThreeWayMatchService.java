package com.valeerp.procurement;

import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ThreeWayMatchService {

    private final VendorBillRepository bills;
    private final PurchaseOrderRepository orders;
    private final ProcurementProperties properties;

    public ThreeWayMatchService(VendorBillRepository bills, PurchaseOrderRepository orders, ProcurementProperties properties) {
        this.bills = bills;
        this.orders = orders;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public ThreeWayMatch.Result match(Long billId) {
        VendorBill bill = bills.findByIdWithLines(billId)
                .orElseThrow(() -> new DomainException("Factura de proveedor no encontrada"));
        if (bill.getPurchaseOrderId() == null) {
            return ThreeWayMatch.notLinked(bill);
        }
        PurchaseOrder order = orders.findByIdWithDetailsAndSupplier(bill.getPurchaseOrderId())
                .orElseThrow(() -> new DomainException("Orden de compra no encontrada"));
        ThreeWayMatch.Tolerance tolerance = new ThreeWayMatch.Tolerance(
                properties.getMatchQuantityTolerance(), properties.getMatchPriceTolerancePercent());
        return ThreeWayMatch.evaluate(bill, order, bills.findByPurchaseOrderId(order.getId()), tolerance);
    }
}
