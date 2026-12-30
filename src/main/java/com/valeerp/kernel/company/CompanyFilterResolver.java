package com.valeerp.kernel.company;

import java.util.function.Supplier;

/** Entrega la compañía activa al filtro de Hibernate. */
public class CompanyFilterResolver implements Supplier<Long> {

    @Override
    public Long get() {
        return CompanyContext.current();
    }
}
