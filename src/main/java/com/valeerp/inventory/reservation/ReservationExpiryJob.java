package com.valeerp.inventory.reservation;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.CompanyDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;

/** Libera reservas huérfanas y conserva las de documentos que sí quedaron confirmados. */
@Component
public class ReservationExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(ReservationExpiryJob.class);
    private static final String SOURCE_PATH = "/api/integration/stock-sources/{service}/{id}";
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";

    private final DocumentReservationRepository repository;
    private final DocumentReservationService service;
    private final RestClient client;
    private final Clock clock;
    private final int batchSize;
    private final CompanyDirectory companies;

    public ReservationExpiryJob(CompanyDirectory companies, DocumentReservationRepository repository, DocumentReservationService service,
                                Clock clock,
                                @Value("${valeerp.commercial.base-url}") String baseUrl,
                                @Value("${valeerp.commercial.timeout}") Duration timeout,
                                @Value("${valeerp.integration.token}") String token,
                                @Value("${valeerp.stock.reservation-expiry-batch}") int batchSize) {
        this.companies = companies;
        this.repository = repository;
        this.service = service;
        this.clock = clock;
        this.batchSize = batchSize;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader(INTEGRATION_HEADER, token).build();
    }

    @Scheduled(fixedDelayString = "${valeerp.stock.reservation-expiry-interval}")
    public void expireOrphans() {
        for (Long companyId : companies.known()) {
            CompanyContext.run(companyId, this::expireCompanyOrphans);
        }
    }

    private void expireCompanyOrphans() {
        for (DocumentReservation reservation : repository.findExpired(clock.instant(), PageRequest.of(0, batchSize))) {
            try {
                SourceState state = client.get()
                        .uri(SOURCE_PATH, reservation.getReferenceService(), reservation.getReferenceId())
                        .header(CompanyContext.HEADER, String.valueOf(reservation.getCompanyId()))
                        .retrieve().body(SourceState.class);
                if (state != null) {
                    service.settleExpired(reservation.getId(), state.committed());
                }
            } catch (RuntimeException ex) {
                log.warn("No se pudo revisar la reserva de stock {}: {}", reservation.getId(), ex.getMessage());
                return;
            }
        }
    }

    record SourceState(boolean committed) {
    }
}
