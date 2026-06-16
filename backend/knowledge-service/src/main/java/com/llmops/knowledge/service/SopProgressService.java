package com.llmops.knowledge.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class SopProgressService {

    /**
     * 关键路径法计算 SOP 进度。
     * weight 优先取 step 中的 "weight" 字段；若无，则 mandatory=true 取 1.0，否则取 0.3，默认 1.0。
     * 进度 = Σ(已完成步骤 weight) / Σ(全部步骤 weight) * 100，取整。
     */
    public int calculateProgress(List<Map<String, Object>> steps) {
        if (steps == null || steps.isEmpty()) {
            return 0;
        }

        double totalWeight = 0.0;
        double doneWeight = 0.0;

        for (Map<String, Object> step : steps) {
            double weight = resolveWeight(step);
            totalWeight += weight;
            if (Boolean.TRUE.equals(step.get("done"))) {
                doneWeight += weight;
            }
        }

        if (totalWeight == 0.0) {
            return 0;
        }

        return (int) Math.round(doneWeight / totalWeight * 100);
    }

    private double resolveWeight(Map<String, Object> step) {
        Object weightObj = step.get("weight");
        if (weightObj instanceof Number) {
            return ((Number) weightObj).doubleValue();
        }
        Object mandatoryObj = step.get("mandatory");
        if (mandatoryObj instanceof Boolean) {
            return Boolean.TRUE.equals(mandatoryObj) ? 1.0 : 0.3;
        }
        return 1.0;
    }
}
