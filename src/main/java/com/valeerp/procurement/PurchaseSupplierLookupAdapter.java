package com.valeerp.procurement;

import com.valeerp.integration.PurchaseSupplierLookupPort;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class PurchaseSupplierLookupAdapter implements PurchaseSupplierLookupPort {

    private final PurchaseOrderRepository orders;

    public PurchaseSupplierLookupAdapter(PurchaseOrderRepository orders) {
        this.orders = orders;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> supplierNameOf(Long purchaseOrderId) {
        return orders.findById(purchaseOrderId).map(PurchaseOrder::getSupplier).map(Supplier::getName);
    }
}
