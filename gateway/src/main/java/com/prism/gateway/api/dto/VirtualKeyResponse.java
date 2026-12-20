package com.prism.gateway.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record VirtualKeyResponse(
        Long id,
        String name,
        List<String> allowedModels,
        BigDecimal monthlyBudgetUsd,
        Integer rpmLimit,
        Long tpmLimit,
        Boolean cacheEnabled,
        BigDecimal cacheThreshold,
        Boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}