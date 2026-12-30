package com.valeerp.procurement;

import com.valeerp.kernel.company.CompanyScopedEntity;
import com.valeerp.kernel.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Producto y cantidad solicitados. {@code reorderRuleId} identifica la sugerencia convertida. */
@Entity
@Table(name = "purchase_requirement_lines", indexes = {
        @Index(name = "idx_requirement_lines_requirement", columnList = "requirement_id"),
        @Index(name = "idx_requirement_lines_reorder_rule", columnList = "reorder_rule_id")
})
public class PurchaseRequirementLine extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requirement_id", nullable = false)
    private PurchaseRequirement requirement;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "reorder_rule_id")
    private Long reorderRuleId;

    protected PurchaseRequirementLine() {
    }

    static PurchaseRequirementLine of(PurchaseRequirement requirement, Long productId, Integer quantity, Long reorderRuleId) {
        if (productId == null) {
            throw new DomainException("La línea del requerimiento exige producto");
        }
        if (quantity == null || quantity <= 0) {
            throw new DomainException("La cantidad del requerimiento debe ser positiva");
        }
        PurchaseRequirementLine line = new PurchaseRequirementLine();
        line.requirement = requirement;
        line.productId = productId;
        line.quantity = quantity;
        line.reorderRuleId = reorderRuleId;
        return line;
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public Long getReorderRuleId() {
        return reorderRuleId;
    }
}
