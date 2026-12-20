package com.prism.gateway.api.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record RequestLogResponse(
        String requestId,
        String requestedModel,
        String model,
        String providerName,
        String status,
        Long inputTokens,
        Long outputTokens,
        BigDecimal costUsd,
        boolean cacheHit,
        boolean fallbackUsed,
        Long latencyMs,
        String routingTier,
        String routingReason,
        Instant createdAt
) {}
