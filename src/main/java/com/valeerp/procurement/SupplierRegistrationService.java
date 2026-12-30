package com.valeerp.procurement;

import com.valeerp.kernel.DomainException;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.procurement.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Alta de proveedores con documento único y registro de auditoría. */
@Service
public class SupplierRegistrationService {

    private final SupplierRepository suppliers;
    private final SupplierAudit audit;

    public SupplierRegistrationService(SupplierRepository suppliers, SupplierAudit audit) {
        this.suppliers = suppliers;
        this.audit = audit;
    }

    public boolean isRegistered(String taxId) {
        return suppliers.findByTaxId(taxId).isPresent();
    }

    @Transactional
    public Supplier register(Supplier incoming) {
        if (isRegistered(incoming.getTaxId())) {
            throw new DomainException("Ya existe un proveedor con el taxId: " + incoming.getTaxId());
        }
        Supplier created = suppliers.save(Supplier.from(incoming));
        audit.created(created);
        return created;
    }
}
