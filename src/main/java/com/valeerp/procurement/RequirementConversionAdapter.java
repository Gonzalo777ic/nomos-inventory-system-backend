package com.valeerp.procurement;

import com.valeerp.integration.ReplenishmentConversionPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

@Component
public class RequirementConversionAdapter implements ReplenishmentConversionPort {

    private final PurchaseRequirementRepository requirements;

    public RequirementConversionAdapter(PurchaseRequirementRepository requirements) {
        this.requirements = requirements;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> pendingRequirements(Collection<Long> ruleIds) {
        Map<Long, Long> pending = new HashMap<>();
        if (ruleIds == null || ruleIds.isEmpty()) {
            return pending;
        }
        requirements.findPendingConversions(ruleIds)
                .forEach(row -> pending.put(row.ruleId(), row.requirementId()));
        return pending;
    }
}
