package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.AutoCaseRuleDTO;
import com.llmops.knowledge.entity.AutoCaseRule;
import com.llmops.knowledge.repository.AutoCaseRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AutoCaseRuleService {
    private final AutoCaseRuleRepository ruleRepository;

    public List<AutoCaseRuleDTO> listRules(UUID workspaceId) {
        return ruleRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId)
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Transactional
    public AutoCaseRuleDTO createRule(UUID workspaceId, AutoCaseRuleDTO dto) {
        AutoCaseRule rule = new AutoCaseRule();
        rule.setWorkspaceId(workspaceId);
        rule.setRuleName(dto.getRuleName());
        rule.setEnabled(dto.getEnabled() != null ? dto.getEnabled() : true);
        rule.setAlarmType(dto.getAlarmType());
        rule.setSeverity(dto.getSeverity());
        rule.setKeywords(dto.getKeywords() != null ? String.join(",", dto.getKeywords()) : null);
        rule.setPriority(dto.getPriority());
        rule.setDescription(dto.getDescription());
        return toDTO(ruleRepository.save(rule));
    }

    @Transactional
    public AutoCaseRuleDTO updateRule(UUID workspaceId, UUID ruleId, AutoCaseRuleDTO dto) {
        AutoCaseRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("Rule not found"));
        if (!rule.getWorkspaceId().equals(workspaceId)) {
            throw new RuntimeException("Access denied");
        }
        rule.setRuleName(dto.getRuleName());
        rule.setEnabled(dto.getEnabled());
        rule.setAlarmType(dto.getAlarmType());
        rule.setSeverity(dto.getSeverity());
        rule.setKeywords(dto.getKeywords() != null ? String.join(",", dto.getKeywords()) : null);
        rule.setPriority(dto.getPriority());
        rule.setDescription(dto.getDescription());
        return toDTO(ruleRepository.save(rule));
    }

    @Transactional
    public void deleteRule(UUID workspaceId, UUID ruleId) {
        AutoCaseRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("Rule not found"));
        if (!rule.getWorkspaceId().equals(workspaceId)) {
            throw new RuntimeException("Access denied");
        }
        ruleRepository.delete(rule);
    }

    private AutoCaseRuleDTO toDTO(AutoCaseRule rule) {
        AutoCaseRuleDTO dto = new AutoCaseRuleDTO();
        dto.setId(rule.getId());
        dto.setRuleName(rule.getRuleName());
        dto.setEnabled(rule.getEnabled());
        dto.setAlarmType(rule.getAlarmType());
        dto.setSeverity(rule.getSeverity());
        dto.setKeywords(rule.getKeywords() != null ? Arrays.asList(rule.getKeywords().split(",")) : null);
        dto.setPriority(rule.getPriority());
        dto.setDescription(rule.getDescription());
        return dto;
    }
}
