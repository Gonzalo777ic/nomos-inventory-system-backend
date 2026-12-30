package com.valeerp.kernel.security;

import com.valeerp.kernel.company.CompanyContextFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/** Exige el permiso declarado en {@link RequiresPermission}. Una escritura sin declaración se rechaza. */
@Component
public class PermissionInterceptor implements HandlerInterceptor {

    private static final Set<String> WRITE_METHODS = Set.of(
            HttpMethod.POST.name(), HttpMethod.PUT.name(), HttpMethod.PATCH.name(), HttpMethod.DELETE.name());
    private static final String APPLICATION_PACKAGE = "com.valeerp.";

    private final PermissionResolver resolver;

    public PermissionInterceptor(PermissionResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)
                || !method.getBeanType().getName().startsWith(APPLICATION_PACKAGE)
                || request.getRequestURI().startsWith(CompanyContextFilter.INTEGRATION_PREFIX)) {
            return true;
        }
        RequiresPermission required = method.getMethodAnnotation(RequiresPermission.class);
        if (required != null) {
            Authentication authentication = authenticated();
            if (!resolver.permissionsOf(authentication).contains(required.value().code())) {
                throw new AccessDeniedException("Permiso requerido: " + required.value().code());
            }
            return true;
        }
        if (WRITE_METHODS.contains(request.getMethod())) {
            throw new AccessDeniedException("Endpoint de escritura sin permiso declarado");
        }
        return true;
    }

    private static Authentication authenticated() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new AuthenticationCredentialsNotFoundException("Se requiere autenticación");
        }
        return authentication;
    }
}
