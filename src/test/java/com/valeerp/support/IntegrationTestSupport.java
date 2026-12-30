package com.valeerp.support;

import com.valeerp.inventory.service.ValeErpInventoryApplication;
import com.valeerp.kernel.security.IdentityAccess;
import com.valeerp.kernel.security.IdentityAccessClient;
import com.valeerp.kernel.security.WritePermission;
import com.valeerp.procurement.PaymentMethodCatalogPort;
import com.valeerp.procurement.PaymentMethodCatalogPort.PaymentMethodRef;
import com.valeerp.procurement.TaxRateCatalogPort;
import com.valeerp.procurement.TaxRateCatalogPort.TaxRateRef;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** Contexto de integración sobre PostgreSQL con identidad simulada. */
@SpringBootTest(classes = ValeErpInventoryApplication.class)
@ActiveProfiles("test")
@Import(IntegrationTestSupport.ExternalServices.class)
public abstract class IntegrationTestSupport {

    public static final long COMPANY_ID = 900_001L;
    public static final TaxRateRef TAX = new TaxRateRef(1L, "IGV", "VAT", new BigDecimal("0.18"));
    public static final PaymentMethodRef PAYMENT = new PaymentMethodRef(1L, "CASH", "Efectivo", "CASH", false);
    public static final String ADMIN = "auth0|integration-admin";
    public static final String WITHOUT_PERMISSIONS = "auth0|integration-guest";

    protected static RequestPostProcessor admin() {
        return user(ADMIN, "ROLE_ADMIN");
    }

    protected static RequestPostProcessor user(String subject, String role) {
        GrantedAuthority authority = new SimpleGrantedAuthority(role);
        return jwt().jwt(token -> token.subject(subject)).authorities(authority);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ExternalServices {

        @Bean
        @Primary
        TaxRateCatalogPort taxRateStub() {
            TaxRateCatalogPort port = mock(TaxRateCatalogPort.class);
            when(port.listActive()).thenReturn(List.of(TAX));
            when(port.require(TAX.id())).thenReturn(TAX);
            return port;
        }

        @Bean
        @Primary
        PaymentMethodCatalogPort paymentMethodStub() {
            PaymentMethodCatalogPort port = mock(PaymentMethodCatalogPort.class);
            when(port.listActive()).thenReturn(List.of(PAYMENT));
            when(port.require(PAYMENT.id())).thenReturn(PAYMENT);
            return port;
        }

        @Bean
        @Primary
        IdentityAccessClient identityAccessStub() {
            IdentityAccessClient client = mock(IdentityAccessClient.class);
            when(client.accessOf(any(Authentication.class)))
                    .thenAnswer(call -> Optional.of(access(call.<Authentication>getArgument(0).getName())));
            when(client.accessOf(anyString(), anyList()))
                    .thenAnswer(call -> Optional.of(access(call.getArgument(0))));
            return client;
        }

        @Bean
        @Primary
        JwtDecoder jwtDecoderStub() {
            return mock(JwtDecoder.class);
        }

        private static IdentityAccess access(String subject) {
            List<String> permissions = WITHOUT_PERMISSIONS.equals(subject) ? List.of()
                    : Arrays.stream(WritePermission.values()).map(WritePermission::code).toList();
            return new IdentityAccess(1L, subject, subject + "@valeerp.test", subject, COMPANY_ID,
                    List.of(new IdentityAccess.Membership(COMPANY_ID, "Compañía de prueba", "OWNER", true)),
                    List.of(), List.of(), permissions);
        }
    }
}
