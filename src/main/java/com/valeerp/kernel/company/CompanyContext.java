package com.valeerp.kernel.company;

import com.valeerp.kernel.DomainException;
import org.springframework.security.access.AccessDeniedException;

import java.util.function.Supplier;

/** Compañía activa del hilo en curso. Sin contexto explícito rige la compañía por defecto. */
public final class CompanyContext {

    public static final String HEADER = "X-Company-Id";

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();
    private static volatile Long defaultCompanyId;
    private static volatile Supplier<Long> defaultResolver;

    private CompanyContext() {
    }

    static void configureDefault(Long companyId) {
        defaultCompanyId = require(companyId);
    }

    static void useResolver(Supplier<Long> resolver) {
        defaultResolver = resolver;
    }

    static boolean hasDefault() {
        return defaultCompanyId != null;
    }

    public static Long defaultCompany() {
        Long current = defaultCompanyId;
        if (current != null) {
            return current;
        }
        if (defaultResolver == null) {
            throw new IllegalStateException("La compañía por defecto no está configurada");
        }
        return defaultResolver.get();
    }

    public static Long current() {
        Long companyId = CURRENT.get();
        return companyId == null ? defaultCompany() : companyId;
    }

    public static boolean isBound() {
        return CURRENT.get() != null;
    }

    public static void bind(Long companyId) {
        CURRENT.set(require(companyId));
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static <T> T within(Long companyId, Supplier<T> action) {
        Long previous = CURRENT.get();
        bind(companyId);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public static void run(Long companyId, Runnable action) {
        within(companyId, () -> {
            action.run();
            return null;
        });
    }

    /** Rechaza una compañía distinta de la activa cuando hay un contexto enlazado. */
    public static void ensureActive(Long companyId) {
        Long active = CURRENT.get();
        if (active != null && companyId != null && !companyId.equals(active)) {
            throw new AccessDeniedException("La compañía indicada no coincide con la compañía activa");
        }
    }

    public static Long require(Long companyId) {
        if (companyId == null || companyId <= 0) {
            throw new DomainException("La compañía indicada no es válida");
        }
        return companyId;
    }
}
