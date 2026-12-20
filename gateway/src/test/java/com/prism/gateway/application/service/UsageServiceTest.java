package com.prism.gateway.application.service;

import com.prism.gateway.domain.entity.Usage;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.UsageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsageServiceTest {

    @Mock
    private UsageRepository usageRepository;

    @InjectMocks
    private UsageService usageService;

    private VirtualKey virtualKey;

    @BeforeEach
    void setUp() {
        virtualKey = new VirtualKey();
        virtualKey.setId(33L);
    }

    @Test
    void recordUsage_shouldSaveUsageRecord() {
        String requestId = "test-request-123";
        String model = "prism-model-a";
        long inputTokens = 100;
        long outputTokens = 500;
        BigDecimal costUsd = new BigDecimal("0.004008");

        when(usageRepository.save(any(Usage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Usage result = usageService.recordUsage(
                virtualKey,
                requestId,
                model,
                inputTokens,
                outputTokens,
                costUsd
        );

        assertNotNull(result);
        assertEquals(33L, result.getVirtualKeyId());
        assertEquals(requestId, result.getRequestId());
        assertEquals(model, result.getModel());
        assertEquals(inputTokens, result.getInputTokens());
        assertEquals(outputTokens, result.getOutputTokens());
        assertEquals(0, costUsd.compareTo(result.getCostUsd()));

        verify(usageRepository).save(any(Usage.class));
    }
}