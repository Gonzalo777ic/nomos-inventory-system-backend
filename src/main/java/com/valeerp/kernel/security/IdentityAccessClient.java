package com.valeerp.kernel.security;

import com.valeerp.kernel.error.ApiException;
import com.valeerp.kernel.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Consulta en identidad las compañías y permisos vigentes de un usuario. */
@Component
public class IdentityAccessClient {

    private static final Logger LOG = LoggerFactory.getLogger(IdentityAccessClient.class);
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";
    private static final String ROLE_PREFIX = "ROLE_";
    private static final String EMAIL_CLAIM = "email";
    private static final int MAX_CACHED = 1000;

    private final RestClient client;
    private final String accessPath;
    private final Duration ttl;
    private final Clock clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public IdentityAccessClient(@Value("${valeerp.identity.base-url}") String baseUrl,
                                @Value("${valeerp.identity.access-path}") String accessPath,
                                @Value("${valeerp.identity.timeout}") Duration timeout,
                                @Value("${valeerp.identity.access-cache-ttl}") Duration ttl,
                                @Value("${valeerp.integration.token}") String token,
                                Clock clock) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader(INTEGRATION_HEADER, token).build();
        this.accessPath = accessPath;
        this.ttl = ttl;
        this.clock = clock;
    }

    public Optional<IdentityAccess> accessOf(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(role -> role != null && role.startsWith(ROLE_PREFIX))
                .sorted()
                .toList();
        Optional<IdentityAccess> access = accessOf(authentication.getName(), roles);
        if (access.isEmpty() && authentication.getPrincipal() instanceof Jwt jwt) {
            String email = jwt.getClaimAsString(EMAIL_CLAIM);
            if (email != null && !email.isBlank()) {
                return accessOf(email, roles);
            }
        }
        return access;
    }

    /** Vacío si identidad no conoce al usuario; error 503 si identidad no responde. */
    public Optional<IdentityAccess> accessOf(String subject, List<String> roles) {
        String key = subject + "|" + String.join(",", roles);
        Instant now = clock.instant();
        Cached cached = cache.get(key);
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return cached.access();
        }
        Optional<IdentityAccess> access = fetch(subject, roles);
        if (cache.size() >= MAX_CACHED) {
            cache.clear();
        }
        cache.put(key, new Cached(access, now.plus(ttl)));
        return access;
    }

    private Optional<IdentityAccess> fetch(String subject, List<String> roles) {
        try {
            IdentityAccess body = client.get()
                    .uri(builder -> {
                        builder.path(accessPath).queryParam("subject", "{subject}");
                        if (!roles.isEmpty()) {
                            builder.queryParam("roles", String.join(",", roles));
                        }
                        return builder.build(subject);
                    })
                    .retrieve().body(IdentityAccess.class);
            if (body == null) {
                throw unavailable();
            }
            return Optional.of(body);
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                return Optional.empty();
            }
            LOG.warn("Identidad rechazó la consulta de acceso: {}", ex.getStatusCode());
            throw unavailable();
        } catch (RestClientException ex) {
            LOG.warn("No se pudo consultar el acceso en identidad: {}", ex.getMessage());
            throw unavailable();
        }
    }

    private static ApiException unavailable() {
        return new ApiException(ErrorCode.SERVICE_UNAVAILABLE,
                "El servicio de identidad no está disponible. Inténtalo de nuevo más tarde.");
    }

    private record Cached(Optional<IdentityAccess> access, Instant expiresAt) {
    }
}
