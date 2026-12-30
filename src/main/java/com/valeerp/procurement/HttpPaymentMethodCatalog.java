package com.valeerp.procurement;

import com.valeerp.kernel.DomainException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.List;

@Component
public class HttpPaymentMethodCatalog implements PaymentMethodCatalogPort {

    private static final String PATH = "/api/integration/payment-methods";
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";
    private static final String UNAVAILABLE = "No se pudo consultar el catálogo de métodos de pago";

    private final RestClient client;

    public HttpPaymentMethodCatalog(@Value("${valeerp.commercial.base-url}") String baseUrl,
                                    @Value("${valeerp.commercial.timeout}") Duration timeout,
                                    @Value("${valeerp.integration.token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader(INTEGRATION_HEADER, token)
                .requestInterceptor(com.valeerp.kernel.company.CompanyHeaderPropagation.INSTANCE).build();
    }

    @Override
    public List<PaymentMethodRef> listActive() {
        try {
            List<PaymentMethodRef> methods = client.get().uri(PATH).retrieve()
                    .body(new ParameterizedTypeReference<List<PaymentMethodRef>>() {
                    });
            if (methods == null) {
                throw new DomainException(UNAVAILABLE);
            }
            return methods;
        } catch (RestClientException ex) {
            throw new DomainException(UNAVAILABLE);
        }
    }

    @Override
    public PaymentMethodRef require(Long paymentMethodId) {
        try {
            PaymentMethodRef method = client.get().uri(PATH + "/{id}", paymentMethodId).retrieve()
                    .body(PaymentMethodRef.class);
            if (method == null || method.id() == null) {
                throw new DomainException(UNAVAILABLE);
            }
            return method;
        } catch (HttpClientErrorException.NotFound ex) {
            throw new DomainException("El método de pago no existe o fue dado de baja");
        } catch (RestClientException ex) {
            throw new DomainException(UNAVAILABLE);
        }
    }
}
