package com.valeerp.kernel.company;

import org.springframework.http.client.ClientHttpRequestInterceptor;

/** Envía la compañía activa en las llamadas de integración salientes. */
public final class CompanyHeaderPropagation {

    public static final ClientHttpRequestInterceptor INSTANCE = (request, body, execution) -> {
        request.getHeaders().set(CompanyContext.HEADER, String.valueOf(CompanyContext.current()));
        return execution.execute(request, body);
    };

    private CompanyHeaderPropagation() {
    }
}
