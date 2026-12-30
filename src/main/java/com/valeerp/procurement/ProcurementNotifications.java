package com.valeerp.procurement;

import com.valeerp.kernel.ErpLinks;
import com.valeerp.notification.NotificationPublisher;
import com.valeerp.notification.NotificationSource;
import com.valeerp.notification.NotificationType;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.procurement.repository.SupplierRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/** Notificaciones de aprobación de compras y vencimiento de facturas de proveedor. */
@Component
public class ProcurementNotifications implements NotificationSource {

    private final NotificationPublisher publisher;
    private final VendorBillRepository bills;
    private final SupplierRepository suppliers;
    private final ProcurementProperties properties;
    private final Clock clock;
    private final String approvalPermission;
    private final String vendorBillPermission;
    private final int dueWindowDays;

    public ProcurementNotifications(NotificationPublisher publisher, VendorBillRepository bills,
                                    SupplierRepository suppliers, ProcurementProperties properties, Clock clock,
                                    @Value("${valeerp.notifications.approval-permission}") String approvalPermission,
                                    @Value("${valeerp.notifications.vendor-bill-permission}") String vendorBillPermission,
                                    @Value("${valeerp.notifications.vendor-bill-window-days}") int dueWindowDays) {
        this.publisher = publisher;
        this.bills = bills;
        this.suppliers = suppliers;
        this.properties = properties;
        this.clock = clock;
        this.approvalPermission = approvalPermission;
        this.vendorBillPermission = vendorBillPermission;
        this.dueWindowDays = dueWindowDays;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void approvalRequested(PurchaseOrder order) {
        String supplier = order.getSupplier() == null ? "" : order.getSupplier().getName() + " · ";
        publisher.publishOnce(NotificationType.APPROVAL,
                "purchase-order-approval:" + order.getId() + ":" + order.getVersion(),
                "Orden de compra #" + order.getId() + " pendiente de aprobación",
                supplier + "Total " + order.getTotalAmount(),
                ErpLinks.PURCHASE_APPROVALS, approvalPermission);
    }

    @Override
    public void scan() {
        LocalDate limit = LocalDate.now(clock).plusDays(dueWindowDays);
        for (VendorBill bill : bills.findByStatus(VendorBillStatus.CONTABILIZADA)) {
            LocalDate due = bill.dueDateOr(properties.getDefaultCreditDays());
            if (due.isAfter(limit)) {
                continue;
            }
            String supplier = suppliers.findById(bill.getSupplierId()).map(Supplier::getName)
                    .map(name -> name + " · ").orElse("");
            publisher.publishOnce(NotificationType.DUE_DATE,
                    "vendor-bill-due:" + bill.getId() + ":" + due,
                    "Factura de proveedor " + bill.getDocumentNumber() + " vence el " + due,
                    supplier + "Total " + bill.getTotalAmount(),
                    ErpLinks.VENDOR_BILLS, vendorBillPermission);
        }
    }
}
