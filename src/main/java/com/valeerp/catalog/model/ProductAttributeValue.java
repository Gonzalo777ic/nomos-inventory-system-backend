package com.valeerp.catalog.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

import java.io.Serializable;

@Entity
@SQLRestriction("deleted_at IS NULL")
@Table(name = "product_attribute_values",
        uniqueConstraints = {@UniqueConstraint(columnNames = {"productId", "attributeId"})})
@IdClass(ProductAttributeValue.ProductAttributeValueId.class)
@Getter
@NoArgsConstructor
@AllArgsConstructor
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
public class ProductAttributeValue extends SoftDeletable {

    @Getter
    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductAttributeValueId implements Serializable {
        private Long productId;
        private Long attributeId;
    }

    @Id
    @NotNull(message = "El ID del producto es obligatorio")
    private Long productId;

    @Id
    @NotNull(message = "El ID del atributo es obligatorio")
    private Long attributeId;

    @NotBlank(message = "El valor del atributo es obligatorio")
    private String value;

    public static ProductAttributeValue assign(Long productId, Long attributeId, String value) {
        if (productId == null || attributeId == null) {
            throw new DomainException("El producto y el atributo son obligatorios");
        }
        ProductAttributeValue assigned = new ProductAttributeValue(productId, attributeId, null);
        assigned.changeValue(value);
        return assigned;
    }

    public void changeValue(String value) {
        if (value == null || value.isBlank()) {
            throw new DomainException("El valor del atributo es obligatorio");
        }
        this.value = value;
    }

    @Override
    @JsonIgnore
    public Long getId() {
        return null;
    }

    @Override
    protected Object domainId() {
        return productId == null || attributeId == null ? null : new ProductAttributeValueId(productId, attributeId);
    }
}
