
package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.RequestLogResponse;
import com.prism.gateway.domain.entity.Usage;
import com.prism.gateway.infrastructure.persistence.repository.UsageRepository;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RequestLogService {

    private final UsageRepository usageRepository;

    public RequestLogService(UsageRepository usageRepository) {
        this.usageRepository = usageRepository;
    }

    public List<RequestLogResponse> getRequestLogs(Long virtualKeyId) {

        List<Usage> usageRecords =
                usageRepository.findByVirtualKeyIdOrderByCreatedAtDesc(
                        virtualKeyId
                );

        return usageRecords.stream()
                .map(usage -> new RequestLogResponse(
                        usage.getRequestId(),
                        usage.getRequestedModel(),
                        usage.getModel(),
                        usage.getProviderName(),
                        usage.getStatus(),
                        usage.getInputTokens(),
                        usage.getOutputTokens(),
                        usage.getCostUsd(),
                        usage.isCacheHit(),
                        usage.isFallbackUsed(),
                        usage.getLatencyMs(),
                        usage.getRoutingTier(),
                        usage.getRoutingReason(),
                        usage.getCreatedAt()
                ))
                .toList();
    }
}
