package com.valeerp.procurement;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.SoftDeletable;
import org.hibernate.annotations.SQLRestriction;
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
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Nivel de aprobación: aplica cuando el total de la orden supera {@code threshold}. */
@Entity
@SQLRestriction("deleted_at IS NULL")
@Table(name = "purchase_approval_levels")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PurchaseApprovalLevel extends SoftDeletable {

    public static final int NAME_MAX = 80;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "threshold_amount", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "threshold_currency", nullable = false, length = 3))
    })
    private Money threshold;

    @Enumerated(EnumType.STRING)
    @Column(name = "approver_role", nullable = false, length = 32)
    private PurchaseApproverRole approverRole;

    public static PurchaseApprovalLevel create(String name, Money threshold, PurchaseApproverRole approverRole) {
        PurchaseApprovalLevel level = new PurchaseApprovalLevel();
        level.revise(name, threshold, approverRole);
        return level;
    }

    public void revise(String name, Money threshold, PurchaseApproverRole approverRole) {
        if (name == null || name.isBlank() || name.trim().length() > NAME_MAX) {
            throw new DomainException("El nombre del nivel es obligatorio y admite hasta " + NAME_MAX + " caracteres");
        }
        if (threshold == null || threshold.isNegative()) {
            throw new DomainException("El monto del nivel debe ser cero o mayor");
        }
        if (approverRole == null) {
            throw new DomainException("El rol aprobador es obligatorio");
        }
        this.name = name.trim();
        this.threshold = threshold;
        this.approverRole = approverRole;
    }

    public boolean appliesTo(Money total) {
        return threshold.currencyCode().equals(total.currencyCode()) && total.isGreaterThan(threshold);
    }
}
