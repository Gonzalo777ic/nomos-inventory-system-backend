package com.valeerp.catalog.pricing;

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
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/** Registro inmutable de un cambio del precio de lista. */
@Entity
@Table(name = "product_price_history", indexes = {
        @Index(name = "ix_price_history_product", columnList = "product_id, changed_at"),
        @Index(name = "ix_price_history_changed_at", columnList = "changed_at")
})
public class PriceHistoryEntry extends CompanyScopedEntity {

    private static final int ACTOR_MAX = 160;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private Long productId;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "previous_amount", precision = 19, scale = 2, updatable = false)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "previous_currency", length = 3, updatable = false))
    })
    private Money previousPrice;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "new_amount", nullable = false, precision = 19, scale = 2, updatable = false)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "new_currency", nullable = false, length = 3, updatable = false))
    })
    private Money newPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private PriceChangeSource source;

    @Column(name = "changed_by", nullable = false, length = ACTOR_MAX, updatable = false)
    private String changedBy;

    @Column(name = "changed_by_name", nullable = false, length = ACTOR_MAX, updatable = false)
    private String changedByName;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    @Column(name = "retired", updatable = false)
    private Boolean retired;

    protected PriceHistoryEntry() {
    }

    public static PriceHistoryEntry record(Long productId, Money previousPrice, Money newPrice,
                                           PriceChangeSource source, PriceActor actor, Instant when) {
        if (productId == null || newPrice == null || source == null || actor == null || when == null) {
            throw new DomainException("El cambio de precio está incompleto");
        }
        PriceHistoryEntry entry = new PriceHistoryEntry();
        entry.productId = productId;
        entry.previousPrice = previousPrice;
        entry.newPrice = newPrice;
        entry.source = source;
        entry.changedBy = clip(actor.id());
        entry.changedByName = clip(actor.name());
        entry.changedAt = when;
        return entry;
    }

    public static PriceHistoryEntry retirement(Long productId, Money price, PriceActor actor, Instant when) {
        PriceHistoryEntry entry = record(productId, price, price, PriceChangeSource.MANUAL, actor, when);
        entry.retired = true;
        return entry;
    }

    public boolean isRetired() {
        return Boolean.TRUE.equals(retired);
    }

    private static String clip(String value) {
        return value.length() <= ACTOR_MAX ? value : value.substring(0, ACTOR_MAX);
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public Money getPreviousPrice() {
        return previousPrice;
    }

    public Money getNewPrice() {
        return newPrice;
    }

    public PriceChangeSource getSource() {
        return source;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public String getChangedByName() {
        return changedByName;
    }

    public Instant getChangedAt() {
        return changedAt;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof PriceHistoryEntry entry && id != null && id.equals(entry.id));
    }

    @Override
    public int hashCode() {
        return PriceHistoryEntry.class.hashCode();
    }
}
