package com.valeerp.procurement;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Límite en memoria por usuario, compartido entre las consultas de RUC y DNI. */
@Component
public class IdentityLookupRateLimiter {

    private final int maxRequests;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Deque<Instant>> hits = new HashMap<>();
    private Instant lastSweep;

    public IdentityLookupRateLimiter(IdentityLookupProperties properties, Clock clock) {
        this.maxRequests = properties.getRateLimitRequests();
        this.window = properties.getRateLimitWindow();
        if (maxRequests <= 0 || window == null || window.isZero() || window.isNegative()) {
            throw new IllegalStateException(
                    "Configura valeerp.procurement.identity.rate-limit-requests y rate-limit-window");
        }
        this.clock = clock;
        this.lastSweep = clock.instant();
    }

    public synchronized void acquire(String actor) {
        Instant now = clock.instant();
        Instant floor = now.minus(window);
        sweep(now, floor);
        Deque<Instant> recent = hits.computeIfAbsent(actor, key -> new ArrayDeque<>());
        while (!recent.isEmpty() && !recent.peekFirst().isAfter(floor)) {
            recent.pollFirst();
        }
        if (recent.size() >= maxRequests) {
            long retryAfter = Math.max(1, Duration.between(now, recent.peekFirst().plus(window)).toSeconds() + 1);
            throw new LimitExceeded(retryAfter);
        }
        recent.addLast(now);
    }

    private void sweep(Instant now, Instant floor) {
        if (now.isBefore(lastSweep.plus(window))) {
            return;
        }
        hits.values().removeIf(recent -> recent.isEmpty() || !recent.peekLast().isAfter(floor));
        lastSweep = now;
    }

    public static final class LimitExceeded extends ResponseStatusException {
        private final long retryAfterSeconds;

        private LimitExceeded(long retryAfterSeconds) {
            super(HttpStatus.TOO_MANY_REQUESTS, "Demasiadas consultas de RUC o DNI. Intenta de nuevo en unos segundos.");
            this.retryAfterSeconds = retryAfterSeconds;
        }

        @Override
        public HttpHeaders getHeaders() {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
            return headers;
        }
    }
}
