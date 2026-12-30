package com.valeerp.notification;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.CompanyDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "valeerp.notifications.scan-enabled", havingValue = "true")
public class NotificationScanJob {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationScanJob.class);

    private final CompanyDirectory companies;
    private final NotificationScanService scanner;

    public NotificationScanJob(CompanyDirectory companies, NotificationScanService scanner) {
        this.companies = companies;
        this.scanner = scanner;
    }

    @Scheduled(fixedDelayString = "${valeerp.notifications.scan-interval}",
            initialDelayString = "${valeerp.notifications.scan-initial-delay}")
    public void run() {
        for (Long companyId : companies.known()) {
            try {
                CompanyContext.run(companyId, scanner::scan);
            } catch (RuntimeException ex) {
                LOG.warn("No se pudieron revisar las notificaciones de la compañía {}: {}", companyId, ex.getMessage());
            }
        }
    }
}
