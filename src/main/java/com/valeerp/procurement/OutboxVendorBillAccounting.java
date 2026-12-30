package com.valeerp.procurement;

import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.outbox.AccountingEvent;
import com.valeerp.outbox.IntegrationEvents;
import com.valeerp.outbox.OutboxPublisher;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Envía los hechos de compra a contabilidad mediante el outbox. */
@Component
public class OutboxVendorBillAccounting implements VendorBillAccountingPort {

    private static final String REFERENCE_PREFIX = "VB-";

    private final OutboxPublisher outbox;
    private final PurchaseOrderRepository orderRepository;
    private final Clock clock;

    public OutboxVendorBillAccounting(OutboxPublisher outbox, PurchaseOrderRepository orderRepository, Clock clock) {
        this.outbox = outbox;
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    @Override
    public String proposeEntry(VendorBill bill) {
        publish(IntegrationEvents.PURCHASE_POSTED, bill, bill.getBillDate());
        return REFERENCE_PREFIX + bill.getId();
    }

    @Override
    public void cancelEntry(VendorBill bill) {
        publish(IntegrationEvents.PURCHASE_CANCELLED, bill, today());
    }

    @Override
    public void recordPayment(VendorBill bill) {
        publish(IntegrationEvents.PURCHASE_PAID, bill, today());
    }

    private void publish(String type, VendorBill bill, LocalDate date) {
        Long companyId = bill.getPurchaseOrderId() == null ? bill.getCompanyId()
                : orderRepository.findById(bill.getPurchaseOrderId()).map(PurchaseOrder::getLegalEntityId)
                .orElse(bill.getCompanyId());
        outbox.publish(type, REFERENCE_PREFIX + bill.getId(), new AccountingEvent(
                bill.getId(),
                bill.getPurchaseOrderId(),
                bill.getDocumentNumber(),
                companyId,
                date,
                bill.getTotalAmount().currencyCode(),
                bill.getUntaxedAmount().amount(),
                bill.getTaxAmount().amount(),
                bill.getTotalAmount().amount(),
                null,
                bill.getPaymentMethodId()));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZoneId.systemDefault()));
    }
}
