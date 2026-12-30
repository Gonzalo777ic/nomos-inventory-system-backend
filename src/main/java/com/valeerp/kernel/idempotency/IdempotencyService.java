package com.valeerp.kernel.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.error.ApiException;
import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.kernel.idempotency.IdempotencyRecord.Status;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Ejecuta una operación una sola vez por compañía, actor, operación y clave. */
@Service
public class IdempotencyService {

    public static final String HEADER = "Idempotency-Key";
    public static final String REPLAY_HEADER = "Idempotency-Replayed";
    private static final String SCOPE = "company_id = ? AND actor = ? AND operation = ? AND idempotency_key = ?";

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final ObjectMapper canonical;
    private final TransactionTemplate transaction;
    private final TransactionTemplate independent;
    private final Clock clock;
    private final Duration ttl;

    public IdempotencyService(JdbcTemplate jdbc, ObjectMapper mapper, PlatformTransactionManager manager, Clock clock,
                              @Value("${valeerp.idempotency.ttl}") Duration ttl) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.canonical = mapper.copy()
                .configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
                .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
        this.transaction = new TransactionTemplate(manager);
        this.independent = new TransactionTemplate(manager);
        this.independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
        this.ttl = ttl;
    }

    public <T> Outcome<T> execute(String key, String operation, Object request, Class<T> type, Supplier<T> action) {
        if (key == null) {
            return new Outcome<>(action.get(), false);
        }
        String normalized = key.trim();
        if (normalized.isEmpty() || normalized.length() > IdempotencyRecord.KEY_MAX) {
            throw new DomainException("La clave de idempotencia no es válida");
        }
        Object[] scope = {CompanyContext.current(), Actors.current(), operation, normalized};
        String hash = hash(request);
        String stored = independent.execute(status -> claim(scope, hash));
        if (stored != null) {
            return new Outcome<>(read(stored, type), true);
        }
        try {
            T result = transaction.execute(status -> {
                T value = action.get();
                jdbc.update("UPDATE idempotency_records SET status = ?, response_body = ? WHERE " + SCOPE,
                        args(new Object[]{Status.COMPLETED.name(), write(mapper, value)}, scope));
                return value;
            });
            return new Outcome<>(result, false);
        } catch (RuntimeException ex) {
            independent.executeWithoutResult(status -> jdbc.update(
                    "UPDATE idempotency_records SET status = ? WHERE " + SCOPE,
                    args(new Object[]{Status.ABANDONED.name()}, scope)));
            throw ex;
        }
    }

    /** Devuelve la respuesta guardada o nulo si este llamador quedó a cargo de la operación. */
    private String claim(Object[] scope, String hash) {
        Instant now = clock.instant();
        Timestamp created = Timestamp.from(now);
        Timestamp expires = Timestamp.from(now.plus(ttl));
        int inserted = jdbc.update("""
                INSERT INTO idempotency_records
                    (company_id, actor, operation, idempotency_key, request_hash, status, created_at, expires_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (company_id, actor, operation, idempotency_key) DO NOTHING
                """, args(scope, new Object[]{hash, Status.IN_PROGRESS.name(), created, expires}));
        if (inserted == 1) {
            return null;
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT request_hash, status, response_body, expires_at FROM idempotency_records WHERE " + SCOPE
                        + " FOR UPDATE", scope);
        Map<String, Object> row = rows.get(0);
        Status state = Status.valueOf((String) row.get("status"));
        Instant expiry = toInstant(row.get("expires_at"));
        if (state == Status.ABANDONED || !expiry.isAfter(now)) {
            jdbc.update("UPDATE idempotency_records SET request_hash = ?, status = ?, response_body = NULL, "
                            + "created_at = ?, expires_at = ? WHERE " + SCOPE,
                    args(new Object[]{hash, Status.IN_PROGRESS.name(), created, expires}, scope));
            return null;
        }
        if (!hash.equals(row.get("request_hash"))) {
            throw new ApiException(ErrorCode.IDEMPOTENCY_CONFLICT, null);
        }
        if (state == Status.IN_PROGRESS) {
            throw new ApiException(ErrorCode.IDEMPOTENCY_IN_PROGRESS, null);
        }
        return (String) row.get("response_body");
    }

    private String hash(Object request) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(write(canonical, request).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private <T> T read(String body, Class<T> type) {
        try {
            return mapper.readValue(body, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("No se pudo leer la respuesta idempotente", ex);
        }
    }

    private static String write(ObjectMapper writer, Object value) {
        try {
            return writer.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("No se pudo serializar la operación idempotente", ex);
        }
    }

    private static Instant toInstant(Object value) {
        if (value instanceof Timestamp timestamp) {
            return timestamp.toInstant();
        }
        if (value instanceof OffsetDateTime offset) {
            return offset.toInstant();
        }
        return (Instant) value;
    }

    private static Object[] args(Object[] head, Object[] tail) {
        Object[] all = new Object[head.length + tail.length];
        System.arraycopy(head, 0, all, 0, head.length);
        System.arraycopy(tail, 0, all, head.length, tail.length);
        return all;
    }

    public record Outcome<T>(T body, boolean replayed) {
    }
}
