package com.valeerp.mrp;

import com.valeerp.kernel.company.CompanyScopedEntity;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Asiento de consumo real o merma de un componente. Inmutable; pertenece al libro de la OF.
 */
@Entity
@Table(name = "mrp_mo_material_entries")
public class MoMaterialEntry extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manufacturing_order_id", nullable = false)
    private ManufacturingOrder manufacturingOrder;

    @Column(name = "component_line_id", nullable = false)
    private Long componentLineId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MoMaterialEntryKind kind;

    @Column(nullable = false)
    private int quantity;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "unit_cost", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "unit_cost_currency", nullable = false, length = 3))
    })
    private Money unitCost;

    @Column(length = 255)
    private String reason;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "recorded_by", nullable = false, length = 120)
    private String recordedBy;

    protected MoMaterialEntry() {
    }

    static MoMaterialEntry record(ManufacturingOrder order, MoComponentLine line, MoMaterialEntryKind kind,
                                  int quantity, Money unitCost, String reason, String actor, Instant when) {
        if (quantity < 0) {
            throw new DomainException("La cantidad no puede ser negativa");
        }
        if (kind == MoMaterialEntryKind.SCRAP) {
            if (quantity == 0) {
                throw new DomainException("La cantidad de merma debe ser positiva");
            }
            if (reason == null || reason.isBlank()) {
                throw new DomainException("Indica el motivo de la merma");
            }
        }
        MoMaterialEntry entry = new MoMaterialEntry();
        entry.manufacturingOrder = order;
        entry.componentLineId = line.getId();
        entry.productId = line.getProductId();
        entry.kind = kind;
        entry.quantity = quantity;
        entry.unitCost = unitCost;
        entry.reason = reason == null || reason.isBlank() ? null : reason.trim();
        entry.recordedAt = when;
        entry.recordedBy = actor;
        return entry;
    }

    public Money totalCost() {
        return unitCost.times(quantity);
    }

    public Long getId() {
        return id;
    }

    public Long getComponentLineId() {
        return componentLineId;
    }

    public Long getProductId() {
        return productId;
    }

    public MoMaterialEntryKind getKind() {
        return kind;
    }

    public int getQuantity() {
        return quantity;
    }

    public Money getUnitCost() {
        return unitCost;
    }

    public String getReason() {
        return reason;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public String getRecordedBy() {
        return recordedBy;
    }
}
