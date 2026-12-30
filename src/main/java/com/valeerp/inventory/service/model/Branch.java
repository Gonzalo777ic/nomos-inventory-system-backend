package com.valeerp.inventory.service.model;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Sucursal de una compañía. Referencia local {@code companyId} (sin Feign a auth).
 */
@Entity
@Table(name = "branches")
public class Branch extends SoftDeletable {

    private static final int CODE_MAX = 40;
    private static final int NAME_MAX = 160;
    private static final int ADDRESS_MAX = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = CODE_MAX)
    private String code;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    @Column(length = ADDRESS_MAX)
    private String address;

    protected Branch() {
    }

    private Branch(Long companyId, String code, String name, String address) {
        this.assignCompany(companyId);
        this.code = code;
        this.name = name;
        this.address = address;
    }

    public static Branch open(Long companyId, String code, String name, String address) {
        requireCompany(companyId);
        requireCode(code);
        requireName(name);
        return new Branch(companyId, normalizeCode(code), name.trim(), blankToNull(address));
    }

    public void rename(String code, String name, String address) {
        requireCode(code);
        requireName(name);
        this.code = normalizeCode(code);
        this.name = name.trim();
        this.address = blankToNull(address);
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    private static void requireCompany(Long companyId) {
        if (companyId == null) {
            throw new DomainException("La sucursal exige companyId");
        }
    }

    private static void requireCode(String code) {
        if (code == null || code.isBlank()) {
            throw new DomainException("El código de sucursal es obligatorio");
        }
        requireLength(normalizeCode(code), CODE_MAX, "El código de sucursal");
    }

    private static void requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new DomainException("El nombre de sucursal es obligatorio");
        }
        requireLength(name.trim(), NAME_MAX, "El nombre de sucursal");
    }

    private static void requireLength(String value, int max, String label) {
        if (value.length() > max) {
            throw new DomainException(label + " admite hasta " + max + " caracteres");
        }
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase();
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        requireLength(value.trim(), ADDRESS_MAX, "La dirección de sucursal");
        return value.trim();
    }
}
