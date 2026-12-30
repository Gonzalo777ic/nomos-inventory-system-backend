package com.valeerp.kernel.company;

import com.valeerp.kernel.security.IdentityAccess;
import com.valeerp.kernel.security.IdentityAccessClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/** Compañías a las que pertenece el actor según identidad. */
@Component
public class CompanyMembershipResolver {

    /** Roles externos que identidad no incorpora a ninguna compañía. */
    private static final Set<String> EXTERNAL_ROLES = Set.of("ROLE_CLIENT", "ROLE_SUPPLIER");

    private final IdentityAccessClient identity;

    public CompanyMembershipResolver(IdentityAccessClient identity) {
        this.identity = identity;
    }

    public Memberships membershipsOf(Authentication authentication) {
        Optional<IdentityAccess> access = identity.accessOf(authentication);
        if (access.isPresent() && !access.get().memberships().isEmpty()) {
            IdentityAccess found = access.get();
            Set<Long> companies = found.companyIds();
            Long preferred = found.defaultCompanyId() != null && companies.contains(found.defaultCompanyId())
                    ? found.defaultCompanyId()
                    : found.memberships().get(0).companyId();
            return new Memberships(companies, preferred);
        }
        if (isExternal(authentication)) {
            Long fallback = CompanyContext.defaultCompany();
            return new Memberships(Set.of(fallback), fallback);
        }
        return new Memberships(Set.of(), null);
    }

    private static boolean isExternal(Authentication authentication) {
        return !authentication.getAuthorities().isEmpty() && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .allMatch(EXTERNAL_ROLES::contains);
    }

    public record Memberships(Set<Long> companies, Long preferred) {
    }
}
