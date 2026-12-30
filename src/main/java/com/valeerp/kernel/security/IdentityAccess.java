package com.valeerp.kernel.security;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Acceso efectivo de un usuario publicado por identidad. */
public record IdentityAccess(
        Long userId,
        String username,
        String email,
        String auth0Id,
        Long defaultCompanyId,
        List<Membership> memberships,
        List<String> roles,
        List<String> groups,
        List<String> permissions
) {

    public IdentityAccess {
        memberships = memberships == null ? List.of() : List.copyOf(memberships);
        roles = roles == null ? List.of() : List.copyOf(roles);
        groups = groups == null ? List.of() : List.copyOf(groups);
        permissions = permissions == null ? List.of() : List.copyOf(permissions);
    }

    public Set<Long> companyIds() {
        return memberships.stream().map(Membership::companyId).collect(Collectors.toSet());
    }

    public record Membership(Long companyId, String legalName, String membershipRole, boolean defaultCompany) {
    }
}
