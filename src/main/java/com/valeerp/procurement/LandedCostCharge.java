package com.valeerp.procurement;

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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "landed_cost_charges")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LandedCostCharge extends CompanyScopedEntity {

    public static final int DESCRIPTION_MAX = 160;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "landed_cost_id", nullable = false)
    private LandedCost landedCost;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LandedCostKind kind;

    @Column(length = DESCRIPTION_MAX)
    private String description;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "amount", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "currency", nullable = false, length = 3))
    })
    private Money amount;

    static LandedCostCharge of(LandedCost owner, LandedCostKind kind, String description, Money amount) {
        if (kind == null) {
            throw new DomainException("El tipo de costo es obligatorio");
        }
        if (amount == null || amount.isZero() || amount.isNegative()) {
            throw new DomainException("El importe del costo debe ser mayor que cero");
        }
        String text = description == null || description.isBlank() ? null : description.trim();
        if (text != null && text.length() > DESCRIPTION_MAX) {
            throw new DomainException("La descripción del costo es demasiado larga");
        }
        LandedCostCharge charge = new LandedCostCharge();
        charge.landedCost = owner;
        charge.kind = kind;
        charge.description = text;
        charge.amount = amount;
        return charge;
    }
}
