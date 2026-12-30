package com.valeerp.inventory;

import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.kernel.error.ProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class IntegrationAuthFilter extends OncePerRequestFilter {

    private final String expectedToken;
    private final ProblemWriter problems;

    public IntegrationAuthFilter(@Value("${valeerp.integration.token}") String expectedToken, ProblemWriter problems) {
        this.problems = problems;
        this.expectedToken = expectedToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!request.getRequestURI().startsWith("/api/integration/")) {
            filterChain.doFilter(request, response);
            return;
        }
        String presented = request.getHeader("X-ValeERP-Integration");
        if (expectedToken.equals(presented)) {
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    "integration",
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_INTERNAL"))
            );
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
            return;
        }
        problems.write(request, response, ErrorCode.UNAUTHENTICATED, "Token de integración inválido");
    }
}
