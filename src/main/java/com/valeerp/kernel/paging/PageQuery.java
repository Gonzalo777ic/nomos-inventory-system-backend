package com.valeerp.kernel.paging;

import com.valeerp.kernel.DomainException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Traduce page, size y sort a una página con orden permitido. */
@Component
public class PageQuery {

    private final int defaultSize;
    private final int maxSize;

    public PageQuery(@Value("${valeerp.paging.default-size}") int defaultSize,
                     @Value("${valeerp.paging.max-size}") int maxSize) {
        this.defaultSize = defaultSize;
        this.maxSize = maxSize;
    }

    public Pageable of(Integer page, Integer size, String sort, Map<String, String> allowed, Sort fallback) {
        int index = page == null ? 0 : page;
        int limit = size == null ? defaultSize : size;
        if (index < 0) {
            throw new DomainException("La página no puede ser negativa");
        }
        if (limit < 1 || limit > maxSize) {
            throw new DomainException("El tamaño de página debe estar entre 1 y " + maxSize);
        }
        Sort order = sort == null || sort.isBlank() ? fallback : parse(sort, allowed);
        if (order.getOrderFor("id") == null) {
            order = order.and(Sort.by("id"));
        }
        return PageRequest.of(index, limit, order);
    }

    private static Sort parse(String sort, Map<String, String> allowed) {
        String[] parts = sort.split(",", -1);
        String property = allowed.get(parts[0].trim());
        if (property == null || parts.length > 2) {
            throw new DomainException("Orden no permitido: " + sort);
        }
        String direction = parts.length == 2 ? parts[1].trim().toLowerCase() : "asc";
        return switch (direction) {
            case "asc" -> Sort.by(Sort.Direction.ASC, property);
            case "desc" -> Sort.by(Sort.Direction.DESC, property);
            default -> throw new DomainException("La dirección de orden debe ser asc o desc");
        };
    }
}
