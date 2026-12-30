package com.valeerp.mrp;

import com.valeerp.kernel.company.CompanyScopedEntity;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Línea de consumo teórico y real de una {@link ManufacturingOrder}.
 * Snapshot al confirmar; no se borra del libro.
 */
@Entity
@Table(name = "mrp_mo_component_lines")
public class MoComponentLine extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manufacturing_order_id", nullable = false)
    private ManufacturingOrder manufacturingOrder;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "planned_quantity", nullable = false)
    private int plannedQuantity;

    @Column(name = "consumed_quantity", nullable = false)
    private int consumedQuantity;

    @Column(name = "scrapped_quantity")
    private Integer scrappedQuantity;

    @Column(name = "consumption_recorded")
    private Boolean consumptionRecorded;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "planned_unit_cost", precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "planned_unit_cost_currency", length = 3))
    })
    private Money plannedUnitCost;

    protected MoComponentLine() {
    }

    static MoComponentLine planned(Long productId, int plannedQuantity, Money plannedUnitCost) {
        if (productId == null) {
            throw new DomainException("La línea de OF exige producto");
        }
        if (plannedQuantity <= 0) {
            throw new DomainException("La cantidad teórica debe ser positiva");
        }
        MoComponentLine line = new MoComponentLine();
        line.productId = productId;
        line.plannedQuantity = plannedQuantity;
        line.consumedQuantity = 0;
        line.scrappedQuantity = 0;
        line.consumptionRecorded = false;
        line.plannedUnitCost = plannedUnitCost;
        return line;
    }

    void attach(ManufacturingOrder order) {
        this.manufacturingOrder = order;
    }

    void addConsumption(int quantity) {
        this.consumedQuantity = Math.addExact(consumedQuantity, quantity);
        this.consumptionRecorded = true;
    }

    void addScrap(int quantity) {
        this.scrappedQuantity = Math.addExact(getScrappedQuantity(), quantity);
    }

    void adoptPlannedUnitCost(Money cost) {
        if (plannedUnitCost == null) {
            this.plannedUnitCost = cost;
        }
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public int getPlannedQuantity() {
        return plannedQuantity;
    }

    public int getConsumedQuantity() {
        return consumedQuantity;
    }

    public int getScrappedQuantity() {
        return scrappedQuantity == null ? 0 : scrappedQuantity;
    }

    public Money getPlannedUnitCost() {
        return plannedUnitCost;
    }

    public boolean isConsumed() {
        return Boolean.TRUE.equals(consumptionRecorded) || consumedQuantity > 0;
    }
}
