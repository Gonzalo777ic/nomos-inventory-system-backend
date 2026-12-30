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
public class HttpTaxRateCatalog implements TaxRateCatalogPort {

    private static final String TAX_RATES_PATH = "/api/integration/tax-rates";
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";
    private static final String UNAVAILABLE = "No se pudo consultar el catálogo de impuestos";

    private final RestClient client;

    public HttpTaxRateCatalog(@Value("${valeerp.commercial.base-url}") String baseUrl,
                              @Value("${valeerp.commercial.timeout}") Duration timeout,
                              @Value("${valeerp.integration.token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader(INTEGRATION_HEADER, token)
                .requestInterceptor(com.valeerp.kernel.company.CompanyHeaderPropagation.INSTANCE)
                .build();
    }

    @Override
    public List<TaxRateRef> listActive() {
        List<TaxRateRef> rates;
        try {
            rates = client.get().uri(TAX_RATES_PATH).retrieve()
                    .body(new ParameterizedTypeReference<List<TaxRateRef>>() {
                    });
        } catch (RestClientException exception) {
            throw new DomainException(UNAVAILABLE);
        }
        if (rates == null) {
            throw new DomainException(UNAVAILABLE);
        }
        return rates;
    }

    @Override
    public TaxRateRef require(Long taxRateId) {
        TaxRateRef rate;
        try {
            rate = client.get().uri(TAX_RATES_PATH + "/{id}", taxRateId).retrieve().body(TaxRateRef.class);
        } catch (HttpClientErrorException.NotFound exception) {
            throw new DomainException("La tasa de impuesto no existe o fue dada de baja");
        } catch (RestClientException exception) {
            throw new DomainException(UNAVAILABLE);
        }
        if (rate == null || rate.rate() == null) {
            throw new DomainException(UNAVAILABLE);
        }
        return rate;
    }
}
