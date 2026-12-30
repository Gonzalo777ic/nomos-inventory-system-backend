package com.valeerp.procurement.model;

import com.valeerp.catalog.model.Product;
import com.valeerp.kernel.company.CompanyScopedEntity;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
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
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Getter
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
@NoArgsConstructor
public class PurchaseOrderDetail extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "El ID de la Orden de Compra es obligatorio")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    @JsonBackReference
    private PurchaseOrder purchaseOrder;

    @NotNull(message = "El ID del Producto es obligatorio")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @NotNull(message = "La cantidad es obligatoria")
    private Integer quantity;

    @Column(name = "received_quantity", nullable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Integer receivedQuantity = 0;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "unit_cost", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "unit_cost_currency", nullable = false, length = 3))
    })
    @NotNull(message = "El costo unitario es obligatorio")
    private Money unitCost;

    /** Lead time de abastecimiento de la línea (días). */
    @Column(name = "lead_time_days")
    private Integer leadTimeDays;

    /** Promesa de entrega de la línea. */
    @Column(name = "promised_delivery_date")
    private LocalDate promisedDeliveryDate;

    @Column(name = "last_received_on")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDate lastReceivedOn;

    public static PurchaseOrderDetail line(PurchaseOrder order, Product product, Integer quantity, Money unitCost,
                                           Integer leadTimeDays, LocalDate promisedDeliveryDate) {
        if (order == null) {
            throw new DomainException("La línea exige una orden de compra");
        }
        PurchaseOrderDetail detail = new PurchaseOrderDetail();
        detail.purchaseOrder = order;
        detail.revise(product, quantity, unitCost);
        detail.leadTimeDays = leadTimeDays;
        detail.promisedDeliveryDate = promisedDeliveryDate;
        return detail;
    }

    public void revise(Product product, Integer quantity, Money unitCost) {
        if (isCancelled()) {
            throw new DomainException("No se edita una línea anulada");
        }
        if (product == null) {
            throw new DomainException("El producto de la línea es obligatorio");
        }
        if (quantity == null || quantity <= 0) {
            throw new DomainException("La cantidad de la línea debe ser mayor que cero");
        }
        if (unitCost == null) {
            throw new DomainException("El costo unitario de la línea es obligatorio");
        }
        this.product = product;
        this.quantity = quantity;
        this.unitCost = unitCost;
    }

    public void moveTo(PurchaseOrder order) {
        if (order == null) {
            throw new DomainException("La línea exige una orden de compra");
        }
        this.purchaseOrder = order;
    }

    public void recordReceiptDate(LocalDate receivedOn) {
        if (receivedOn != null && (lastReceivedOn == null || receivedOn.isAfter(lastReceivedOn))) {
            this.lastReceivedOn = receivedOn;
        }
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "line_status", length = 16)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private PurchaseOrderDetailStatus status = PurchaseOrderDetailStatus.ACTIVE;

    @Column(name = "cancelled_at")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant cancelledAt;

    @Column(name = "cancelled_by", length = 120)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String cancelledBy;

    public PurchaseOrderDetailStatus getStatus() {
        return status == null ? PurchaseOrderDetailStatus.ACTIVE : status;
    }

    @JsonIgnore
    public boolean isCancelled() {
        return getStatus() == PurchaseOrderDetailStatus.CANCELLED;
    }

    void cancel(String actor, Instant when) {
        if (isCancelled()) {
            throw new DomainException("La línea ya está anulada");
        }
        if (receivedQuantity != null && receivedQuantity > 0) {
            throw new DomainException("No se anula una línea con recepciones");
        }
        this.status = PurchaseOrderDetailStatus.CANCELLED;
        this.cancelledAt = when;
        this.cancelledBy = actor;
    }

    public int residualQuantity() {
        if (isCancelled()) {
            return 0;
        }
        int ordered = quantity == null ? 0 : quantity;
        int received = receivedQuantity == null ? 0 : receivedQuantity;
        return Math.max(0, ordered - received);
    }

    public boolean isFullyReceived() {
        return isCancelled() || (residualQuantity() == 0 && quantity != null && quantity > 0);
    }

    public void applyReceipt(int qty) {
        if (qty <= 0) {
            throw new DomainException("La cantidad recibida debe ser mayor que cero");
        }
        if (qty > residualQuantity()) {
            throw new DomainException("La recepción supera la cantidad residual de la línea");
        }
        int current = receivedQuantity == null ? 0 : receivedQuantity;
        this.receivedQuantity = current + qty;
    }
}
