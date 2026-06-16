package com.llmops.ai.billing;

import com.llmops.ai.provider.ModelProviderAdapter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CostCalculator {

    public double calculateCost(
        int inputTokens,
        int outputTokens,
        ModelProviderAdapter provider,
        String model
    ) {
        double inputCost = (inputTokens / 1000.0) * provider.getInputPrice(model);
        double outputCost = (outputTokens / 1000.0) * provider.getOutputPrice(model);

        return inputCost + outputCost;
    }
}
