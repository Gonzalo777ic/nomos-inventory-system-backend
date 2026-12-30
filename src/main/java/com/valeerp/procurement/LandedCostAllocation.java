package com.valeerp.procurement;

import com.valeerp.integration.PurchaseStockPort;
import com.valeerp.kernel.company.CompanyScopedEntity;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "landed_cost_allocations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LandedCostAllocation extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "landed_cost_id", nullable = false)
    private LandedCost landedCost;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name")
    private String productName;

    @Column(name = "received_quantity", nullable = false)
    private int receivedQuantity;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "received_value", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "received_value_currency", nullable = false, length = 3))
    })
    private Money receivedValue;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "allocated", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "allocated_currency", nullable = false, length = 3))
    })
    private Money allocated;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "capitalized", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "capitalized_currency", nullable = false, length = 3))
    })
    private Money capitalized;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "average_before", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "average_before_currency", nullable = false, length = 3))
    })
    private Money averageBefore;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "average_after", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "average_after_currency", nullable = false, length = 3))
    })
    private Money averageAfter;

    static LandedCostAllocation of(LandedCost owner, LandedCostAllocator.Share share,
                                   PurchaseStockPort.Revaluation revaluation) {
        LandedCostAllocation allocation = new LandedCostAllocation();
        allocation.landedCost = owner;
        allocation.productId = share.target().productId();
        allocation.productName = share.target().productName();
        allocation.receivedQuantity = share.target().quantity();
        allocation.receivedValue = share.target().receivedValue();
        allocation.allocated = share.amount();
        allocation.capitalized = revaluation.applied();
        allocation.averageBefore = revaluation.averageBefore();
        allocation.averageAfter = revaluation.averageAfter();
        return allocation;
    }

    static Money landedUnitCost(Money receivedValue, Money allocated, int quantity) {
        return Money.of(receivedValue.plus(allocated).amount()
                .divide(BigDecimal.valueOf(quantity), Money.SCALE, Money.ROUNDING), receivedValue.currency());
    }
}
