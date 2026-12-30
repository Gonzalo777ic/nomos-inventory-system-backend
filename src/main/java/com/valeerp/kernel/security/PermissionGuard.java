package com.valeerp.kernel.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Set;

/** Verifica permisos efectivos dentro de los casos de uso. */
@Component
public class PermissionGuard {

    private final PermissionResolver resolver;

    public PermissionGuard(PermissionResolver resolver) {
        this.resolver = resolver;
    }

    public Set<String> current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AuthenticationCredentialsNotFoundException("Se requiere autenticación");
        }
        return resolver.permissionsOf(authentication);
    }

    public void require(WritePermission permission) {
        if (!current().contains(permission.code())) {
            throw new AccessDeniedException("Permiso requerido: " + permission.code());
        }
    }
}
