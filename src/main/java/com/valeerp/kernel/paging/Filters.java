package com.valeerp.kernel.paging;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Acumula condiciones opcionales de una búsqueda paginada. */
public final class Filters<T> {

    private static final char ESCAPE = '\\';

    private final Root<T> root;
    private final CriteriaBuilder cb;
    private final List<Predicate> predicates = new ArrayList<>();

    public Filters(Root<T> root, CriteriaBuilder cb) {
        this.root = root;
        this.cb = cb;
    }

    public Filters<T> equal(String field, Object value) {
        if (value != null) {
            predicates.add(cb.equal(path(field), value));
        }
        return this;
    }

    public Filters<T> search(String q, String... fields) {
        if (q == null || q.isBlank()) {
            return this;
        }
        String escaped = q.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        String pattern = "%" + escaped + "%";
        Predicate[] matches = new Predicate[fields.length];
        for (int i = 0; i < fields.length; i++) {
            @SuppressWarnings("unchecked")
            Path<String> field = (Path<String>) path(fields[i]);
            Expression<String> value = cb.lower(field);
            matches[i] = cb.like(value, pattern, ESCAPE);
        }
        predicates.add(cb.or(matches));
        return this;
    }

    public Filters<T> between(String field, LocalDate from, LocalDate to) {
        Path<LocalDateTime> date = root.get(field);
        if (from != null) {
            predicates.add(cb.greaterThanOrEqualTo(date, from.atStartOfDay()));
        }
        if (to != null) {
            predicates.add(cb.lessThan(date, to.plusDays(1).atStartOfDay()));
        }
        return this;
    }

    public Predicate build() {
        return cb.and(predicates.toArray(Predicate[]::new));
    }

    private Path<?> path(String field) {
        Path<?> current = root;
        for (String part : field.split("\\.")) {
            current = current.get(part);
        }
        return current;
    }
}
