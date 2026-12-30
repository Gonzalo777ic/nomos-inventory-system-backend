package com.valeerp.inventory.service.config;

import com.valeerp.inventory.IntegrationAuthFilter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.CompanyContextFilter;
import com.valeerp.kernel.error.SecurityProblemHandler;
import com.valeerp.kernel.idempotency.IdempotencyService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.cors.CorsConfiguration;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final String rolesClaim;
    private final String allowedOriginPatterns;
    private final IntegrationAuthFilter integrationAuthFilter;
    private final CompanyContextFilter companyContextFilter;
    private final SecurityProblemHandler problemHandler;

    public SecurityConfig(@Value("${valeerp.security.roles-claim}") String rolesClaim,
                          @Value("${valeerp.cors.allowed-origin-patterns}") String allowedOriginPatterns,
                          IntegrationAuthFilter integrationAuthFilter,
                          CompanyContextFilter companyContextFilter,
                          SecurityProblemHandler problemHandler) {
        this.companyContextFilter = companyContextFilter;
        this.problemHandler = problemHandler;
        this.rolesClaim = rolesClaim;
        this.allowedOriginPatterns = allowedOriginPatterns;
        this.integrationAuthFilter = integrationAuthFilter;
    }

    /**
     * SOLUCIÓN CRÍTICA: Ignora completamente la ruta de imágenes
     * antes de que se ejecuten los filtros de seguridad.
     */
    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<CompanyContextFilter> companyFilterRegistration() {
        var registration = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(companyContextFilter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public WebSecurityCustomizer webSecurityCustomizer() {

        return (web) -> web.ignoring().requestMatchers("/images/**");
    }


    /**
     * Define la cadena de filtros de seguridad para el servicio de Inventario.
     * Convierte el servicio en un Resource Server.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http

                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/catalog/**").permitAll()
                        .requestMatchers("/api/integration/**").hasAuthority("ROLE_INTERNAL")
                        .requestMatchers(HttpMethod.GET,
                                "/api/inventory/products",
                                "/api/inventory/products/*",
                                "/api/inventory/warehouses",
                                "/api/inventory/warehouses/*")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_VENDOR", "ROLE_SUPPLIER", "ROLE_CLIENT", "ROLE_INVENTORY_MANAGER", "ROLE_COMPRAS")
                        .requestMatchers(HttpMethod.GET, "/api/inventory/items/product/*", "/api/inventory/items/product/*/total-stock")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_VENDOR", "ROLE_SUPPLIER", "ROLE_CLIENT", "ROLE_COMPRAS")
                        .requestMatchers("/api/inventory/cycle-counts/**", "/api/inventory/pickings/**")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_VENDOR", "ROLE_SUPPLIER", "ROLE_CLIENT", "ROLE_INVENTORY_MANAGER")
                        .requestMatchers(HttpMethod.GET,
                                "/api/inventory/stock-dashboard",
                                "/api/inventory/products",
                                "/api/inventory/products/*",
                                "/api/inventory/products/*/stock",
                                "/api/inventory/units-of-measure",
                                "/api/inventory/warehouses",
                                "/api/inventory/warehouses/*")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_VENDOR", "ROLE_SUPPLIER", "ROLE_CLIENT", "ROLE_INVENTORY_MANAGER")
                        .requestMatchers("/api/inventory/reorder-rules", "/api/inventory/reorder-rules/**")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_VENDOR", "ROLE_SUPPLIER", "ROLE_CLIENT", "ROLE_INVENTORY_MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/inventory/internal-locations",
                                "/api/inventory/internal-locations/**")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_VENDOR", "ROLE_INVENTORY_MANAGER", "ROLE_AUDITOR",
                                "ROLE_COMPRAS")
                        .requestMatchers("/api/inventory/internal-locations", "/api/inventory/internal-locations/**",
                                "/api/inventory/valuation", "/api/inventory/kardex",
                                "/api/inventory/transfers", "/api/inventory/transfers/**",
                                "/api/inventory/traceability", "/api/inventory/traceability/**")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_VENDOR", "ROLE_INVENTORY_MANAGER", "ROLE_AUDITOR")
                        .requestMatchers(HttpMethod.GET, "/api/inventory/lots", "/api/inventory/serials")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_VENDOR", "ROLE_SUPPLIER", "ROLE_CLIENT",
                                "ROLE_INVENTORY_MANAGER", "ROLE_AUDITOR")
                        .requestMatchers("/api/inventory/**").hasAnyAuthority("ROLE_ADMIN", "ROLE_VENDOR", "ROLE_SUPPLIER", "ROLE_CLIENT")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(integrationAuthFilter, BearerTokenAuthenticationFilter.class)
                .addFilterAfter(companyContextFilter, BearerTokenAuthenticationFilter.class)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(problemHandler)
                        .accessDeniedHandler(problemHandler))

                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(problemHandler)
                        .accessDeniedHandler(problemHandler)
                        .jwt(jwt -> jwt

                                .jwtAuthenticationConverter(jwtAuthenticationConverter())
                        )
                );

        return http.build();
    }

    /**
     * Crea un conversor personalizado para extraer los roles de los claims de Auth0.
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<String> roles = jwt.getClaimAsStringList(rolesClaim);
            if (roles == null) {
                return Collections.emptyList();
            }
            return roles.stream()
                    .map(role -> new SimpleGrantedAuthority(role))
                    .collect(Collectors.toList());
        });
        return converter;
    }

    /**
     * Configuración básica de CORS.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of(allowedOriginPatterns.split(",")).stream()
                .map(String::trim)
                .filter(pattern -> !pattern.isEmpty())
                .toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*", IdempotencyService.HEADER, CompanyContext.HEADER));
        configuration.setExposedHeaders(List.of(IdempotencyService.REPLAY_HEADER, "Retry-After", "Content-Disposition"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}