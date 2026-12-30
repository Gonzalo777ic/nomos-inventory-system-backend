package com.valeerp.kernel;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.Hibernate;

import java.util.Objects;

/**
 * Base de las entidades: igualdad por id de dominio.
 * Dos instancias sin id solo son iguales si son la misma referencia.
 */
@MappedSuperclass
public abstract class DomainEntity {

    public abstract Long getId();

    @JsonIgnore
    protected Object domainId() {
        return getId();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof DomainEntity entity) || Hibernate.getClass(this) != Hibernate.getClass(entity)) {
            return false;
        }
        Object id = domainId();
        return id != null && Objects.equals(id, entity.domainId());
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}
