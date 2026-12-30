package com.valeerp.kernel.company;

import com.valeerp.kernel.error.ApiException;
import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.kernel.security.IdentityAccess;
import com.valeerp.kernel.security.IdentityAccessClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/** Obtiene de identidad la compañía por defecto del sistema y recuerda el último valor recibido. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DefaultCompanyResolver implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DefaultCompanyResolver.class);

    private final IdentityAccessClient identity;
    private final JdbcTemplate jdbc;
    private final String referenceSubject;

    public DefaultCompanyResolver(IdentityAccessClient identity, JdbcTemplate jdbc,
                                  @Value("${valeerp.company.default-reference-subject}") String referenceSubject) {
        this.identity = identity;
        this.jdbc = jdbc;
        this.referenceSubject = referenceSubject;
        CompanyContext.useResolver(this::require);
    }

    @Override
    public void run(ApplicationArguments args) {
        require();
    }

    public Long require() {
        if (CompanyContext.hasDefault()) {
            return CompanyContext.defaultCompany();
        }
        synchronized (this) {
            if (!CompanyContext.hasDefault()) {
                CompanyContext.configureDefault(resolve());
            }
            return CompanyContext.defaultCompany();
        }
    }

    private Long resolve() {
        try {
            Long companyId = fromIdentity();
            jdbc.update("INSERT INTO default_company_snapshot (id, company_id) VALUES (1, ?) "
                    + "ON CONFLICT (id) DO UPDATE SET company_id = EXCLUDED.company_id", companyId);
            return companyId;
        } catch (ApiException ex) {
            List<Long> known = jdbc.queryForList("SELECT company_id FROM default_company_snapshot WHERE id = 1",
                    Long.class);
            if (known.isEmpty()) {
                throw ex;
            }
            LOG.warn("Identidad no disponible; se usa la última compañía por defecto conocida {}", known.get(0));
            return known.get(0);
        }
    }

    private Long fromIdentity() {
        IdentityAccess access = identity.accessOf(referenceSubject, List.of()).orElseThrow(this::missing);
        Long companyId = access.memberships().stream()
                .filter(IdentityAccess.Membership::defaultCompany)
                .map(IdentityAccess.Membership::companyId)
                .findFirst()
                .orElse(access.defaultCompanyId());
        if (companyId == null || companyId <= 0) {
            throw missing();
        }
        return companyId;
    }

    private ApiException missing() {
        return new ApiException(ErrorCode.SERVICE_UNAVAILABLE, "Identidad no informó la compañía por defecto.");
    }
}
