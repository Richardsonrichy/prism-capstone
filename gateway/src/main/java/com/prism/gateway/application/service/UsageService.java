
package com.prism.gateway.application.service;

import com.prism.gateway.domain.entity.Usage;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.UsageRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class UsageService {

    private final UsageRepository usageRepository;

    public UsageService(UsageRepository usageRepository) {
        this.usageRepository = usageRepository;
    }

    @Transactional
    public Usage recordUsage(
            VirtualKey virtualKey,
            String requestId,
            String model,
            long inputTokens,
            long outputTokens,
            BigDecimal costUsd,
            String providerName,
            boolean cacheHit,
            boolean fallbackUsed,
            String status,
            Long latencyMs
    ) {
        return recordUsage(
                virtualKey, requestId, model, inputTokens, outputTokens,
                costUsd, providerName, cacheHit, fallbackUsed, status,
                latencyMs, model, null, null
        );
    }

    @Transactional
    public Usage recordUsage(
            VirtualKey virtualKey,
            String requestId,
            String model,
            long inputTokens,
            long outputTokens,
            BigDecimal costUsd,
            String providerName,
            boolean cacheHit,
            boolean fallbackUsed,
            String status,
            Long latencyMs,
            String requestedModel,
            String routingTier,
            String routingReason
    ) {
        Usage usage = new Usage();

        usage.setVirtualKeyId(virtualKey.getId());
        usage.setRequestId(requestId);
        usage.setModel(model);
        usage.setRequestedModel(requestedModel);
        usage.setRoutingTier(routingTier);
        usage.setRoutingReason(routingReason);
        usage.setInputTokens(inputTokens);
        usage.setOutputTokens(outputTokens);
        usage.setCostUsd(costUsd);

        usage.setProviderName(providerName);
        usage.setCacheHit(cacheHit);
        usage.setFallbackUsed(fallbackUsed);
        usage.setStatus(status);
        usage.setLatencyMs(latencyMs);

        return usageRepository.save(usage);
    }

    // Retained temporarily for existing callers.
    @Transactional
    public Usage recordUsage(
            VirtualKey virtualKey,
            String requestId,
            String model,
            long inputTokens,
            long outputTokens,
            BigDecimal costUsd
    ) {
        return recordUsage(
                virtualKey,
                requestId,
                model,
                inputTokens,
                outputTokens,
                costUsd,
                null,
                false,
                false,
                "SUCCESS",
                null
        );
    }
}
