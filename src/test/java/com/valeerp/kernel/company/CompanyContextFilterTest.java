package com.valeerp.kernel.company;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.valeerp.kernel.error.ApiException;
import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.kernel.error.ProblemWriter;
import com.valeerp.kernel.security.IdentityAccess;
import com.valeerp.kernel.security.IdentityAccessClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CompanyContextFilterTest {

    private final IdentityAccessClient identity = mock(IdentityAccessClient.class);
    private final CompanyContextFilter filter = new CompanyContextFilter(new CompanyMembershipResolver(identity),
            mock(DefaultCompanyResolver.class), new ProblemWriter(new ObjectMapper()));

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        CompanyContext.clear();
    }

    @Test
    void bindsCompanyListedInMemberships() throws Exception {
        signIn(1L, List.of(1L, 2L));
        AtomicReference<Long> seen = new AtomicReference<>();

        filter.doFilter(request("2"), new MockHttpServletResponse(),
                (req, res) -> seen.set(CompanyContext.current()));

        assertEquals(2L, seen.get());
        assertFalse(CompanyContext.isBound());
    }

    @Test
    void rejectsCompanyOutsideMemberships() throws Exception {
        signIn(1L, List.of(1L));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request("9"), response, new MockFilterChain());

        assertEquals(403, response.getStatus());
        assertEquals("ACCESS_DENIED", new ObjectMapper().readTree(response.getContentAsString()).get("code").asText());
    }

    @Test
    void usesIdentityDefaultCompanyWithoutHeader() throws Exception {
        signIn(3L, List.of(1L, 3L));
        AtomicReference<Long> seen = new AtomicReference<>();

        filter.doFilter(new MockHttpServletRequest("GET", "/api/inventory/products"), new MockHttpServletResponse(),
                (req, res) -> seen.set(CompanyContext.current()));

        assertEquals(3L, seen.get());
    }

    @Test
    void failsWithServiceUnavailableWhenIdentityIsDown() throws Exception {
        signIn(1L, List.of(1L));
        when(identity.accessOf(any(Authentication.class)))
                .thenThrow(new ApiException(ErrorCode.SERVICE_UNAVAILABLE, null));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request("1"), response, new MockFilterChain());

        assertEquals(503, response.getStatus());
    }

    private static MockHttpServletRequest request(String company) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/inventory/products");
        request.addHeader(CompanyContext.HEADER, company);
        return request;
    }

    private void signIn(Long defaultCompany, List<Long> companies) {
        List<IdentityAccess.Membership> memberships = companies.stream()
                .map(id -> new IdentityAccess.Membership(id, "Compañía " + id, "MEMBER", id.equals(defaultCompany)))
                .toList();
        when(identity.accessOf(any(Authentication.class))).thenReturn(Optional.of(new IdentityAccess(1L, "actor",
                null, "auth0|actor", defaultCompany, memberships, List.of(), List.of(), List.of())));
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("auth0|actor").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }
}
