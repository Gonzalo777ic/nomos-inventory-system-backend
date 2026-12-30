package com.valeerp.procurement;

import com.valeerp.audit.AuditAction;
import com.valeerp.audit.AuditEntityType;
import com.valeerp.audit.AuditHistoryService;
import com.valeerp.audit.AuditSnapshot;
import com.valeerp.procurement.model.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Registra los cambios de un proveedor en el historial de auditoría. */
@Component
public class SupplierAudit {

    private final AuditHistoryService audit;

    public SupplierAudit(AuditHistoryService audit) {
        this.audit = audit;
    }

    public static AuditSnapshot snapshot(Supplier supplier) {
        return AuditSnapshot.empty()
                .put("name", supplier.getName())
                .put("taxId", supplier.getTaxId())
                .put("email", supplier.getEmail())
                .put("phone", supplier.getPhone())
                .put("address", supplier.getAddress())
                .put("contactName", supplier.getContactName())
                .put("countryCode", supplier.getCountryCode())
                .put("documentKind", supplier.getDocumentKind())
                .put("standing", supplier.getStanding())
                .put("specialCode", supplier.getSpecialCode())
                .put("mtcAuthorization", supplier.getMtcAuthorization())
                .put("voucherTypeId", supplier.getVoucherTypeId())
                .put("currencyCode", supplier.getCurrencyCode())
                .put("paymentTermId", supplier.getPaymentTermId())
                .put("taxRateId", supplier.getTaxRateId())
                .put("streetType", supplier.getStreetType())
                .put("streetName", supplier.getStreetName())
                .put("streetNumber", supplier.getStreetNumber())
                .put("apartment", supplier.getApartment())
                .put("district", supplier.getDistrict())
                .retirement(supplier);
    }

    @Transactional
    public void created(Supplier supplier) {
        audit.record(AuditEntityType.SUPPLIER, supplier, AuditAction.CREATE, AuditSnapshot.empty(),
                snapshot(supplier));
    }

    @Transactional
    public void updated(Supplier supplier, AuditSnapshot before) {
        audit.record(AuditEntityType.SUPPLIER, supplier, AuditAction.UPDATE, before, snapshot(supplier));
    }

    @Transactional
    public void retired(Supplier supplier, AuditSnapshot before) {
        audit.record(AuditEntityType.SUPPLIER, supplier, AuditAction.RETIRE, before, snapshot(supplier));
    }
}
