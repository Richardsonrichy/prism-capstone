
package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.ChatCompletionRequest;
import com.prism.gateway.api.dto.ChatMessageRequest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CostEstimationServiceTest {

    @Mock
    private ModelPricingService modelPricingService;

    @InjectMocks
    private CostEstimationService costEstimationService;

    @Test
    void estimateInputTokens_shouldCalculateTokensFromMessageCharacters() {

        ChatMessageRequest message = new ChatMessageRequest();
        message.setRole("user");
        message.setContent("Hello Prism");

        ChatCompletionRequest request =
                org.mockito.Mockito.mock(ChatCompletionRequest.class);

        when(request.getMessages()).thenReturn(List.of(message));

        long estimatedTokens =
                costEstimationService.estimateInputTokens(request);

        // "user" (4 characters) + "Hello Prism" (11 characters)
        // Total = 15 characters; estimated tokens = 15 / 4, rounded up.
        assertEquals(4L, estimatedTokens);
    }

    @Test
    void estimateCost_shouldCalculateEstimatedRequestCost() {

        ChatMessageRequest message = new ChatMessageRequest();
        message.setRole("user");
        message.setContent("Hello Prism");

        ChatCompletionRequest request =
                org.mockito.Mockito.mock(ChatCompletionRequest.class);

        when(request.getMessages()).thenReturn(List.of(message));

        BigDecimal expectedCost = new BigDecimal("0.000808");

        when(modelPricingService.calculateCost(
                "prism-model-a",
                4L,
                100L
        )).thenReturn(expectedCost);

        BigDecimal actualCost =
                costEstimationService.estimateCost(
                        request,
                        "prism-model-a"
                );

        assertEquals(0, expectedCost.compareTo(actualCost));
    }

    @Test
    void estimateCost_shouldThrowExceptionForUnknownModel() {

        ChatMessageRequest message = new ChatMessageRequest();
        message.setRole("user");
        message.setContent("Hello Prism");

        ChatCompletionRequest request =
                org.mockito.Mockito.mock(ChatCompletionRequest.class);

        when(request.getMessages()).thenReturn(List.of(message));

        when(modelPricingService.calculateCost(
                "unknown-model",
                4L,
                100L
        )).thenThrow(
                new IllegalArgumentException(
                        "Pricing not configured for model: unknown-model"
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> costEstimationService.estimateCost(
                        request,
                        "unknown-model"
                )
        );
    }
}
