package com.llmops.knowledge.service;

import com.llmops.knowledge.entity.AutoCaseRule;
import com.llmops.knowledge.repository.AutoCaseRuleRepository;
import com.llmops.knowledge.repository.FaultCaseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RuleOptimizationService {
    private final AutoCaseRuleRepository ruleRepository;
    private final FaultCaseRepository faultCaseRepository;

    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void optimizeRules() {
        List<AutoCaseRule> rules = ruleRepository.findAll();
        for (AutoCaseRule rule : rules) {
            if (rule.getTriggerCount() > 10) {
                double successRate = rule.getSuccessCount().doubleValue() / rule.getTriggerCount();
                int newWeight = (int) (successRate * 150);
                rule.setWeight(Math.max(50, Math.min(150, newWeight)));
                ruleRepository.save(rule);
            }
        }
    }

    public void recordRuleTrigger(UUID ruleId, boolean success) {
        ruleRepository.findById(ruleId).ifPresent(rule -> {
            rule.setTriggerCount(rule.getTriggerCount() + 1);
            if (success) {
                rule.setSuccessCount(rule.getSuccessCount() + 1);
            }
            ruleRepository.save(rule);
        });
    }
}
