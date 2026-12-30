package com.valeerp.inventory.adapter;

import com.valeerp.inventory.reorder.ReorderRule;
import com.valeerp.inventory.reorder.ReorderRuleRepository;
import com.valeerp.integration.ReplenishmentRulePort;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ReorderRuleLookupAdapter implements ReplenishmentRulePort {

    private final ReorderRuleRepository rules;

    public ReorderRuleLookupAdapter(ReorderRuleRepository rules) {
        this.rules = rules;
    }

    @Override
    public Optional<Long> lockProductOf(Long reorderRuleId) {
        return rules.lockById(reorderRuleId).map(ReorderRule::getProductId);
    }
}
