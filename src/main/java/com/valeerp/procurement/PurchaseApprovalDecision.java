package com.valeerp.procurement;

import com.valeerp.kernel.company.CompanyScopedEntity;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** Registro inmutable de quién resolvió la aprobación de una orden. */
@Entity
@Table(name = "purchase_approval_decisions", indexes = @Index(name = "ix_purchase_approval_decisions_order", columnList = "purchase_order_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PurchaseApprovalDecision extends CompanyScopedEntity {

    public enum Outcome { APPROVED, REJECTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "purchase_order_id", nullable = false)
    private Long purchaseOrderId;

    @Column(name = "level_name", length = PurchaseApprovalLevel.NAME_MAX)
    private String levelName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Outcome outcome;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "order_total", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "order_total_currency", nullable = false, length = 3))
    })
    private Money orderTotal;

    @Column(name = "decided_by", nullable = false, length = 120)
    private String decidedBy;

    @Column(name = "decided_at", nullable = false)
    private Instant decidedAt;

    public static PurchaseApprovalDecision of(Long orderId, String levelName, Outcome outcome, Money total, String actor, Instant when) {
        PurchaseApprovalDecision decision = new PurchaseApprovalDecision();
        decision.purchaseOrderId = orderId;
        decision.levelName = levelName;
        decision.outcome = outcome;
        decision.orderTotal = total;
        decision.decidedBy = actor;
        decision.decidedAt = when;
        return decision;
    }
}
