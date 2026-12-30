package com.valeerp.catalog.analysis;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

@Component
public class HttpProductSalesSource implements ProductSalesPort {

    private static final Logger LOG = LoggerFactory.getLogger(HttpProductSalesSource.class);
    private static final String PATH = "/api/integration/sales/product-totals";
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";
    private static final String UNAVAILABLE = "No se pudieron consultar las ventas del servicio comercial";

    private final RestClient client;

    public HttpProductSalesSource(@Value("${valeerp.commercial.base-url}") String baseUrl,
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
    public List<ProductSales> netSales(LocalDate from, LocalDate toExclusive) {
        List<Wire> rows;
        try {
            rows = client.get()
                    .uri(builder -> builder.path(PATH)
                            .queryParam("from", from.toString())
                            .queryParam("toExclusive", toExclusive.toString())
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<Wire>>() {
                    });
        } catch (RestClientException exception) {
            LOG.warn("Fallo al consultar ventas para el análisis ABC", exception);
            throw new DomainException(UNAVAILABLE);
        }
        if (rows == null) {
            throw new DomainException(UNAVAILABLE);
        }
        return rows.stream()
                .map(row -> new ProductSales(row.productId(), row.units(), Money.of(row.amount(), row.currency())))
                .toList();
    }

    record Wire(Long productId, int units, BigDecimal amount, String currency) {
    }
}
