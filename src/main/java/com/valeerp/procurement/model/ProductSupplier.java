package com.valeerp.procurement.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.SoftDeletable;
import org.hibernate.annotations.SQLRestriction;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

@Entity
@SQLRestriction("deleted_at IS NULL")
@Table(name = "product_suppliers",
        uniqueConstraints = {@UniqueConstraint(columnNames = {"productId", "supplierId"})})
@IdClass(ProductSupplier.ProductSupplierId.class)
@Getter
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
@NoArgsConstructor
@AllArgsConstructor
public class ProductSupplier extends SoftDeletable {

    @Getter
    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductSupplierId implements Serializable {
        private Long productId;
        private Long supplierId;
    }

    @Id
    @NotNull
    private Long productId;

    @Id
    @NotNull
    private Long supplierId;

    private String supplierProductCode;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "unit_cost", nullable = false, precision = 19, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "unit_cost_currency", nullable = false, length = 3))
    })
    @NotNull
    private Money unitCost;

    @NotNull
    @Min(0)
    private Integer leadTimeDays;

    @NotNull
    private Boolean isPreferred = false;

    @NotNull
    private Boolean isActive = true;

    public static ProductSupplier link(Long productId, Long supplierId, ProductSupplier terms) {
        if (productId == null || supplierId == null) {
            throw new DomainException("El producto y el proveedor son obligatorios");
        }
        ProductSupplier relation = new ProductSupplier();
        relation.productId = productId;
        relation.supplierId = supplierId;
        relation.reviseTerms(terms);
        return relation;
    }

    public void reviseTerms(ProductSupplier terms) {
        if (terms.unitCost == null) {
            throw new DomainException("El costo unitario del proveedor es obligatorio");
        }
        if (terms.leadTimeDays == null || terms.leadTimeDays < 0) {
            throw new DomainException("El plazo de entrega del proveedor no es válido");
        }
        this.supplierProductCode = terms.supplierProductCode;
        this.unitCost = terms.unitCost;
        this.leadTimeDays = terms.leadTimeDays;
        this.isPreferred = Boolean.TRUE.equals(terms.isPreferred);
        this.isActive = Boolean.TRUE.equals(terms.isActive);
    }

    public void dropPreference() {
        this.isPreferred = false;
    }

    @Override
    @JsonIgnore
    public Long getId() {
        return null;
    }

    @Override
    protected Object domainId() {
        return productId == null || supplierId == null ? null : new ProductSupplierId(productId, supplierId);
    }
}
