package com.valeerp.kernel.company;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.valeerp.kernel.DomainEntity;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

/** Entidad de negocio que pertenece a una sola compañía. */
@MappedSuperclass
@FilterDef(name = CompanyScopedEntity.FILTER,
        parameters = @ParamDef(name = CompanyScopedEntity.PARAMETER, type = Long.class,
                resolver = CompanyFilterResolver.class),
        autoEnabled = true, applyToLoadByKey = true)
@Filter(name = CompanyScopedEntity.FILTER, condition = CompanyScopedEntity.CONDITION)
public abstract class CompanyScopedEntity extends DomainEntity {

    public static final String FILTER = "companyScope";
    public static final String PARAMETER = "scopeCompanyId";
    public static final String CONDITION = "company_id = :" + PARAMETER;

    @Column(name = "company_id", updatable = false)
    private Long companyId;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public Long getCompanyId() {
        return companyId;
    }

    protected void assignCompany(Long companyId) {
        CompanyContext.ensureActive(companyId);
        this.companyId = companyId;
    }

    /** Compañía que la entidad declara por sí misma, si la tiene. */
    @JsonIgnore
    protected Long declaredCompany() {
        return companyId;
    }

    @PrePersist
    protected void bindCompany() {
        Long declared = declaredCompany();
        CompanyContext.ensureActive(declared);
        this.companyId = declared == null ? CompanyContext.current() : declared;
    }

    @PreUpdate
    protected void checkCompany() {
        CompanyContext.ensureActive(companyId);
        CompanyContext.ensureActive(declaredCompany());
    }
}
