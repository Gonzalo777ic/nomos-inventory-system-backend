package com.valeerp.kernel.security;

import com.valeerp.catalog.CatalogProductController;
import com.valeerp.catalog.CatalogProductService;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.procurement.PurchaseOrderApiController;
import com.valeerp.procurement.PurchaseOrderService;
import com.valeerp.kernel.idempotency.IdempotencyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.method.HandlerMethod;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PermissionInterceptorTest {

    private final CatalogProductService products = mock(CatalogProductService.class);
    private final PurchaseOrderService orders = mock(PurchaseOrderService.class);
    private Set<String> granted = Set.of();
    private final PermissionInterceptor interceptor = new PermissionInterceptor(authentication -> granted);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new CatalogProductController(products),
                        new PurchaseOrderApiController(orders, mock(IdempotencyService.class)))
                .addInterceptors(interceptor)
                .setControllerAdvice(new DomainExceptionHandler())
                .build();
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deniesProductRetirementWithoutPermission() throws Exception {
        signIn("ROLE_ADMIN", WritePermission.CATALOG_PRODUCT_WRITE.code());

        mvc.perform(delete("/api/catalog/product-masters/7"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.title").value("Acceso denegado"))
                .andExpect(jsonPath("$.message").value("No tienes permiso para realizar esta acción."))
                .andExpect(jsonPath("$.detail").value("No tienes permiso para realizar esta acción."))
                .andExpect(jsonPath("$.instance").value("/api/catalog/product-masters/7"))
                .andExpect(jsonPath("$.errors").isEmpty());
        verify(products, never()).retire(7L);
    }

    @Test
    void deniesPurchaseApprovalWithoutPermission() throws Exception {
        signIn("ROLE_COMPRAS", WritePermission.PURCHASE_ORDER_WRITE.code());

        mvc.perform(post("/api/procurement/purchase-orders/3/approve"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        verify(orders, never()).approve(3L);
    }

    @Test
    void rejectsAnonymousWrite() throws Exception {
        mvc.perform(delete("/api/catalog/product-masters/7"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void allowsWriteWithPermission() throws Exception {
        signIn("ROLE_ADMIN", WritePermission.CATALOG_PRODUCT_UNLINK.code());

        mvc.perform(delete("/api/catalog/product-masters/7")).andExpect(status().isNoContent());
        verify(products).retire(7L);
    }

    @Test
    void deniesUndeclaredWriteAndLeavesIntegrationToItsToken() throws Exception {
        HandlerMethod handler = new HandlerMethod(new Endpoints(), Endpoints.class.getMethod("undeclared"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThrows(AccessDeniedException.class, () -> interceptor.preHandle(
                new MockHttpServletRequest("POST", "/api/test"), response, handler));
        assertTrue(interceptor.preHandle(
                new MockHttpServletRequest("POST", "/api/integration/stock/issue"), response, handler));
    }

    @Test
    void roleFallbackOnlyGrantsPermissionsOfTheActorRole() {
        IdentityPermissionResolver resolver =
                new IdentityPermissionResolver(mock(IdentityAccessClient.class), true);
        signIn("ROLE_CLIENT");

        Set<String> client = resolver.permissionsOf(SecurityContextHolder.getContext().getAuthentication());
        assertTrue(client.isEmpty());

        signIn("ROLE_COMPRAS");
        Set<String> buyer = resolver.permissionsOf(SecurityContextHolder.getContext().getAuthentication());
        assertTrue(buyer.contains(WritePermission.PURCHASE_ORDER_CREATE.code()));
    }

    private void signIn(String role, String... permissions) {
        granted = Set.of(permissions);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "auth0|actor", null, List.of(new SimpleGrantedAuthority(role))));
    }

    static class Endpoints {
        public void undeclared() {
        }
    }
}
