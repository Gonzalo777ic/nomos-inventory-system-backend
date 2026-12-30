package com.valeerp.demo.scenario;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.DefaultCompanyResolver;
import com.valeerp.procurement.ProcurementProperties;
import com.valeerp.procurement.PurchaseApproverRole;
import com.valeerp.procurement.TaxRateCatalogPort;
import com.valeerp.procurement.TaxRateCatalogPort.TaxRateRef;
import com.valeerp.procurement.VendorBillDtos.VendorBillResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Carga el escenario de demostración en la compañía por defecto mediante los casos de uso reales.
 * Espera a que comercial publique la tasa de impuesto configurada.
 */
@Component
@ConditionalOnProperty(name = DemoScenarioSeeder.ENABLED, havingValue = "true")
public class DemoScenarioSeeder {

    static final String ENABLED = "valeerp.demo.enabled";

    private static final Logger LOG = LoggerFactory.getLogger(DemoScenarioSeeder.class);

    private final DemoScenarioMasters masters;
    private final DemoScenarioPurchasing purchasing;
    private final TaxRateCatalogPort taxRates;
    private final ProcurementProperties procurement;
    private final DefaultCompanyResolver defaultCompany;
    private final TransactionTemplate transaction;
    private final String actor;
    private volatile boolean ready;
    private volatile boolean finished;

    public DemoScenarioSeeder(DemoScenarioMasters masters, DemoScenarioPurchasing purchasing,
                              TaxRateCatalogPort taxRates, ProcurementProperties procurement,
                              DefaultCompanyResolver defaultCompany, PlatformTransactionManager transactions,
                              @Value("${valeerp.demo.actor}") String actor) {
        this.masters = masters;
        this.purchasing = purchasing;
        this.taxRates = taxRates;
        this.procurement = procurement;
        this.defaultCompany = defaultCompany;
        this.transaction = new TransactionTemplate(transactions);
        this.actor = actor;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        ready = true;
        attempt();
    }

    @Scheduled(fixedDelayString = "${valeerp.demo.retry-interval}",
            initialDelayString = "${valeerp.demo.retry-interval}")
    public synchronized void attempt() {
        if (!ready || finished) {
            return;
        }
        Long companyId = defaultCompany.require();
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContextHolder.setContext(securityContext());
        try {
            CompanyContext.run(companyId, () -> seed(companyId));
        } catch (RuntimeException ex) {
            finished = true;
            LOG.error("No se pudo cargar el escenario de demostración", ex);
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    private void seed(Long companyId) {
        if (purchasing.isComplete()) {
            finished = true;
            LOG.info("El escenario de demostración ya está cargado ({})", DemoScenarioData.BILL_NUMBER);
            return;
        }
        Optional<TaxRateRef> tax = taxRate();
        if (tax.isEmpty()) {
            LOG.warn("Escenario de demostración en espera: comercial no publica una tasa {} vigente",
                    procurement.getDefaultTaxKind());
            return;
        }
        VendorBillResponse bill = transaction.execute(status -> {
            Long warehouseId = masters.warehouse(companyId);
            Map<String, Long> products = masters.catalog();
            return purchasing.purchase(companyId, warehouseId, products, tax.get());
        });
        finished = true;
        LOG.info("Escenario de demostración cargado en la compañía {}: {} por {} {}", companyId,
                DemoScenarioData.BILL_NUMBER, bill.totalAmount().currencyCode(), bill.totalAmount().amount());
    }

    private Optional<TaxRateRef> taxRate() {
        List<TaxRateRef> rates;
        try {
            rates = taxRates.listActive();
        } catch (DomainException ex) {
            return Optional.empty();
        }
        String kind = procurement.getDefaultTaxKind();
        return rates.stream()
                .filter(rate -> rate.rate() != null
                        && (kind.equalsIgnoreCase(rate.name()) || kind.equalsIgnoreCase(rate.kind())))
                .min(Comparator.comparing((TaxRateRef rate) -> !kind.equalsIgnoreCase(rate.name()))
                        .thenComparing(TaxRateRef::id));
    }

    private SecurityContext securityContext() {
        List<SimpleGrantedAuthority> authorities = Arrays.stream(PurchaseApproverRole.values())
                .map(role -> new SimpleGrantedAuthority(role.name()))
                .toList();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(actor, null, authorities));
        return context;
    }
}
