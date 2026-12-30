package com.valeerp.kernel.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

/**
 * Resuelve los permisos efectivos desde identidad. Con el respaldo por rol activo,
 * los roles que ya operaban cada endpoint conservan su acceso.
 */
@Component
public class IdentityPermissionResolver implements PermissionResolver {

    private final IdentityAccessClient identity;
    private final boolean roleFallback;

    public IdentityPermissionResolver(IdentityAccessClient identity,
                                      @Value("${valeerp.security.permission-role-fallback}") boolean roleFallback) {
        this.identity = identity;
        this.roleFallback = roleFallback;
    }

    @Override
    public Set<String> permissionsOf(Authentication authentication) {
        Set<String> granted = new HashSet<>();
        Set<String> roles = new HashSet<>();
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            roles.add(authority.getAuthority());
        }
        identity.accessOf(authentication).ifPresent(access -> {
            granted.addAll(access.permissions());
            roles.addAll(access.roles());
        });
        if (roleFallback) {
            for (WritePermission permission : WritePermission.values()) {
                if (permission.roles().stream().anyMatch(roles::contains)) {
                    granted.add(permission.code());
                }
            }
        }
        return granted;
    }
}
