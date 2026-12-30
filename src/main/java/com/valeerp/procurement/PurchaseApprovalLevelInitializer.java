package com.valeerp.procurement;

import com.valeerp.kernel.Money;
import com.valeerp.kernel.company.CompanyContext;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Siembra los niveles de aprobación iniciales. */
@Component
public class PurchaseApprovalLevelInitializer implements ApplicationRunner {

    private final PurchaseApprovalLevelRepository levels;
    private final ProcurementProperties properties;

    public PurchaseApprovalLevelInitializer(PurchaseApprovalLevelRepository levels,
                                            ProcurementProperties properties) {
        this.levels = levels;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (levels.countIncludingRetired(CompanyContext.current()) > 0) {
            return;
        }
        for (ProcurementProperties.ApprovalLevelSeed seed : properties.getApprovalLevels()) {
            levels.save(PurchaseApprovalLevel.create(
                    seed.getName(),
                    Money.of(seed.getThreshold(), properties.getApprovalThresholdCurrency()),
                    seed.getRole()));
        }
    }
}
