package com.valeerp.mrp;

import com.valeerp.kernel.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * Datos comerciales de la OF, heredados de la antigua orden de producción.
 */
@Embeddable
public class ManufacturingContext {

    @Column(name = "legal_entity_id")
    private Long legalEntityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "production_cycle", length = 16)
    private ProductionCycle cycle;

    @Column(name = "client_id")
    private Long clientId;

    @Column(name = "sales_order_ref", length = 64)
    private String salesOrderRef;

    protected ManufacturingContext() {
    }

    public static ManufacturingContext of(Long legalEntityId, Integer cycle, Long clientId, String salesOrderRef) {
        if (clientId != null && clientId <= 0) {
            throw new DomainException("El cliente no es válido");
        }
        ManufacturingContext context = new ManufacturingContext();
        context.legalEntityId = legalEntityId;
        context.cycle = cycle == null ? null : ProductionCycle.require(cycle);
        context.clientId = clientId;
        context.salesOrderRef = salesOrderRef == null || salesOrderRef.isBlank() ? null : salesOrderRef.trim();
        return context;
    }

    public Long getLegalEntityId() {
        return legalEntityId;
    }

    public ProductionCycle getCycle() {
        return cycle;
    }

    public Long getClientId() {
        return clientId;
    }

    public String getSalesOrderRef() {
        return salesOrderRef;
    }
}
