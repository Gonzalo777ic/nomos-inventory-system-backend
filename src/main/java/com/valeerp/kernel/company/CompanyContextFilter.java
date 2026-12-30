package com.valeerp.kernel.company;

import com.valeerp.kernel.company.CompanyMembershipResolver.Memberships;
import com.valeerp.kernel.error.ApiException;
import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.kernel.error.ProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Fija la compañía activa de cada solicitud a partir de {@code X-Company-Id}. */
@Component
public class CompanyContextFilter extends OncePerRequestFilter {

    public static final String INTEGRATION_PREFIX = "/api/integration/";
    private static final String API_PREFIX = "/api/";
    private static final String PUBLIC_PREFIX = "/api/catalog/";

    private final CompanyMembershipResolver memberships;
    private final DefaultCompanyResolver defaultCompany;
    private final ProblemWriter problems;

    public CompanyContextFilter(CompanyMembershipResolver memberships, DefaultCompanyResolver defaultCompany,
                                ProblemWriter problems) {
        this.memberships = memberships;
        this.defaultCompany = defaultCompany;
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(API_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String raw = request.getHeader(CompanyContext.HEADER);
        Long requested = null;
        if (raw != null && !raw.isBlank()) {
            try {
                requested = Long.parseLong(raw.trim());
            } catch (NumberFormatException ex) {
                requested = 0L;
            }
            if (requested <= 0) {
                problems.write(request, response, ErrorCode.VALIDATION_ERROR, "La compañía indicada no es válida");
                return;
            }
        }
        if (isAnonymousProtected(request)) {
            chain.doFilter(request, response);
            return;
        }
        Long active;
        try {
            active = resolve(request, requested);
        } catch (ApiException ex) {
            problems.write(request, response, ex.code(), ex.getMessage());
            return;
        }
        if (active == null) {
            problems.write(request, response, ErrorCode.ACCESS_DENIED, "No perteneces a la compañía indicada");
            return;
        }
        CompanyContext.bind(active);
        response.setHeader(CompanyContext.HEADER, active.toString());
        try {
            chain.doFilter(request, response);
        } finally {
            CompanyContext.clear();
        }
    }

    private static boolean isAnonymousProtected(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return anonymous() && !uri.startsWith(INTEGRATION_PREFIX) && !uri.startsWith(PUBLIC_PREFIX);
    }

    private static boolean anonymous() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken;
    }

    private Long resolve(HttpServletRequest request, Long requested) {
        if (request.getRequestURI().startsWith(INTEGRATION_PREFIX)) {
            return requested == null ? defaultCompany.require() : requested;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (anonymous()) {
            Long fallback = defaultCompany.require();
            return requested == null || requested.equals(fallback) ? fallback : null;
        }
        Memberships allowed = memberships.membershipsOf(authentication);
        if (requested != null) {
            return allowed.companies().contains(requested) ? requested : null;
        }
        return allowed.preferred();
    }
}
