package com.valeerp.kernel;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.valeerp.kernel.company.CompanyScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

/** Auditoría de creación y modificación. Las filas anteriores a estas columnas quedan en nulo. */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class AuditableEntity extends CompanyScopedEntity {

    private static final int ACTOR_LENGTH = 180;

    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @CreatedBy
    @Column(name = "created_by", length = ACTOR_LENGTH, updatable = false)
    private String createdBy;

    @LastModifiedDate
    @Column(name = "updated_at")
    private Instant updatedAt;

    @LastModifiedBy
    @Column(name = "updated_by", length = ACTOR_LENGTH)
    private String updatedBy;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public Instant getCreatedAt() {
        return createdAt;
    }

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public String getCreatedBy() {
        return createdBy;
    }

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public String getUpdatedBy() {
        return updatedBy;
    }
}
