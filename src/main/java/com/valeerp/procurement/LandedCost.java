package com.valeerp.procurement;

import com.valeerp.integration.PurchaseStockPort;
import com.valeerp.kernel.company.CompanyScopedEntity;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Costos de adquisición que se suman al costo de los productos recibidos en una orden. */
@Entity
@Table(name = "landed_costs", indexes = @Index(name = "ix_landed_costs_order", columnList = "purchase_order_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LandedCost extends CompanyScopedEntity {

    public static final int REFERENCE_MAX = 80;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Getter(AccessLevel.NONE)
    private Long version;

    @Column(name = "purchase_order_id", nullable = false)
    private Long purchaseOrderId;

    @Column(length = REFERENCE_MAX)
    private String reference;

    @Column(name = "cost_date", nullable = false)
    private LocalDate costDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "allocation_method", nullable = false, length = 16)
    private LandedCostAllocationMethod allocationMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LandedCostStatus status;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "total_currency", nullable = false, length = 3))
    })
    private Money total;

    @Column(name = "applied_at")
    private Instant appliedAt;

    @Column(name = "applied_by", length = 120)
    private String appliedBy;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancelled_by", length = 120)
    private String cancelledBy;

    @OneToMany(mappedBy = "landedCost", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<LandedCostCharge> charges = new ArrayList<>();

    @OneToMany(mappedBy = "landedCost", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<LandedCostAllocation> allocations = new ArrayList<>();

    public static LandedCost draft(Long purchaseOrderId, String reference, LocalDate costDate,
                                   LandedCostAllocationMethod method, String currency) {
        if (purchaseOrderId == null || costDate == null || method == null) {
            throw new DomainException("La orden, la fecha y el método de reparto son obligatorios");
        }
        String text = reference == null || reference.isBlank() ? null : reference.trim();
        if (text != null && text.length() > REFERENCE_MAX) {
            throw new DomainException("La referencia es demasiado larga");
        }
        LandedCost cost = new LandedCost();
        cost.purchaseOrderId = purchaseOrderId;
        cost.reference = text;
        cost.costDate = costDate;
        cost.allocationMethod = method;
        cost.status = LandedCostStatus.DRAFT;
        cost.total = Money.zero(currency);
        return cost;
    }

    public void addCharge(LandedCostKind kind, String description, Money amount) {
        requireDraft();
        LandedCostCharge charge = LandedCostCharge.of(this, kind, description, amount);
        total = total.plus(charge.getAmount());
        charges.add(charge);
    }

    public List<LandedCostAllocator.Share> plan(List<LandedCostAllocator.Target> targets) {
        if (charges.isEmpty()) {
            throw new DomainException("Registra al menos un costo");
        }
        return LandedCostAllocator.allocate(total, targets, allocationMethod);
    }

    public void apply(List<LandedCostAllocator.Target> targets, PurchaseStockPort stock, String actor, Instant when) {
        requireDraft();
        String reason = "Costo de adquisición #" + id + " OC " + purchaseOrderId;
        for (LandedCostAllocator.Share share : plan(targets)) {
            if (share.amount().isZero()) {
                continue;
            }
            PurchaseStockPort.Revaluation revaluation = stock.revalue(
                    purchaseOrderId, share.target().productId(), share.amount(), id, reason);
            allocations.add(LandedCostAllocation.of(this, share, revaluation));
        }
        status = LandedCostStatus.APPLIED;
        appliedAt = when;
        appliedBy = actor;
    }

    public void cancel(PurchaseStockPort stock, String actor, Instant when) {
        if (status == LandedCostStatus.CANCELLED) {
            throw new DomainException("El costo ya está anulado");
        }
        if (status == LandedCostStatus.APPLIED) {
            String reason = "Reverso costo de adquisición #" + id + " OC " + purchaseOrderId;
            for (LandedCostAllocation allocation : allocations) {
                stock.reverseRevaluation(purchaseOrderId, allocation.getProductId(), allocation.getAllocated(),
                        allocation.getCapitalized(), id, reason);
            }
        }
        status = LandedCostStatus.CANCELLED;
        cancelledAt = when;
        cancelledBy = actor;
    }

    public List<LandedCostCharge> getCharges() {
        return Collections.unmodifiableList(charges);
    }

    public List<LandedCostAllocation> getAllocations() {
        return Collections.unmodifiableList(allocations);
    }

    private void requireDraft() {
        if (status != LandedCostStatus.DRAFT) {
            throw new DomainException("Solo se modifica o aplica un costo en borrador");
        }
    }
}
