package com.prism.gateway.api.dto;

import java.math.BigDecimal;
import java.util.List;

public record UsageSummaryResponse(

        Long virtualKeyId,

        String virtualKeyName,

        Long totalRequests,

        Long totalInputTokens,

        Long totalOutputTokens,

        BigDecimal totalCostUsd,

        BigDecimal monthlyBudgetUsd,

        BigDecimal remainingBudgetUsd,

        List<ModelUsage> modelUsage,

        Long cacheHits,

        Long cacheMisses,

        BigDecimal cacheHitRate

) {

    public record ModelUsage(

            String model,

            Long totalRequests,

            Long totalInputTokens,

            Long totalOutputTokens,

            BigDecimal totalCostUsd

    ) {
    }
}