
package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.ChatCompletionRequest;
import com.prism.gateway.api.dto.ChatMessageRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class CostEstimationService {

    private static final int CHARACTERS_PER_TOKEN = 4;

    private final ModelPricingService modelPricingService;

    @Value("${prism.budget.default-estimated-output-tokens:100}")
    private long defaultEstimatedOutputTokens = 100;

    public CostEstimationService(
            ModelPricingService modelPricingService
    ) {
        this.modelPricingService = modelPricingService;
    }

    public BigDecimal estimateCost(
            ChatCompletionRequest request,
            String resolvedModel
    ) {

        long estimatedInputTokens = estimateInputTokens(request);
        long estimatedOutputTokens = estimateOutputTokens();

        return modelPricingService.calculateCost(
                resolvedModel,
                estimatedInputTokens,
                estimatedOutputTokens
        );
    }

    public long estimateInputTokens(ChatCompletionRequest request) {

        long totalCharacters = 0;

        for (ChatMessageRequest message : request.getMessages()) {
            totalCharacters += message.getRole().length();
            totalCharacters += message.getContent().length();
        }

        return (totalCharacters + CHARACTERS_PER_TOKEN - 1)
                / CHARACTERS_PER_TOKEN;
    }

    public long estimateOutputTokens() {
        return defaultEstimatedOutputTokens;
    }

    public long estimateTotalTokens(ChatCompletionRequest request) {

        return Math.addExact(
                estimateInputTokens(request),
                estimateOutputTokens()
        );
    }
}
