package com.valeerp.kernel.security;

import org.springframework.security.core.Authentication;

import java.util.Set;

/** Permisos ACL vigentes del actor autenticado. */
public interface PermissionResolver {

    Set<String> permissionsOf(Authentication authentication);
}
