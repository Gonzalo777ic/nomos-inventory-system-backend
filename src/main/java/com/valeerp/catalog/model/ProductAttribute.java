package com.valeerp.catalog.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "product_attributes")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
public class ProductAttribute extends SoftDeletable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "El nombre del atributo es obligatorio")
    @Column(nullable = false)
    private String name;

    @NotBlank(message = "El tipo de dato es obligatorio")
    private String dataType;

    public static ProductAttribute define(String name, String dataType) {
        ProductAttribute attribute = new ProductAttribute();
        attribute.redefine(name, dataType);
        return attribute;
    }

    public void redefine(String name, String dataType) {
        if (name == null || name.isBlank() || dataType == null || dataType.isBlank()) {
            throw new DomainException("El nombre y el tipo de dato del atributo son obligatorios");
        }
        this.name = name;
        this.dataType = dataType;
    }
}
