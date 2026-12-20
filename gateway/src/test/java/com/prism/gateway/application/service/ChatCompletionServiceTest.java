
package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.ChatCompletionRequest;
import com.prism.gateway.api.dto.ChatCompletionResponse;
import com.prism.gateway.api.dto.ChatMessageRequest;
import com.prism.gateway.application.context.GatewayRequestContext;
import com.prism.gateway.application.exception.BudgetExceededException;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.provider.ModelAliasResolver;
import com.prism.gateway.provider.ModelRouter;
import com.prism.gateway.provider.ProviderExecutionResult;
import com.prism.gateway.provider.ProviderRequest;
import com.prism.gateway.provider.ProviderResponse;
import com.prism.gateway.provider.ProviderRouter;
import com.prism.gateway.provider.ProviderStreamExecutionResult;
import com.prism.gateway.provider.ProviderStreamResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ChatCompletionServiceTest {

    @Mock
    private BudgetService budgetService;

    @Mock
    private CostEstimationService costEstimationService;

    @Mock
    private UsageService usageService;

    @Mock
    private ProviderRouter providerRouter;

    @Mock
    private ModelPricingService modelPricingService;

    @Mock
    private ModelRouter modelRouter;

    @Mock
    private ModelAliasResolver modelAliasResolver;

    @Mock
    private PromptComplexityClassifier promptComplexityClassifier;

    @Mock
    private SemanticCacheService semanticCacheService;

    // Added for TPM enforcement
    @Mock
    private TokenRateLimitService tokenRateLimitService;

    @InjectMocks
    private ChatCompletionService chatCompletionService;

    private VirtualKey virtualKey;
    private GatewayRequestContext context;
    private ChatCompletionRequest chatRequest;
    private BigDecimal estimatedCost;
    private ProviderResponse providerResponse;
    private ProviderExecutionResult executionResult;
    private List<Double> testEmbedding;

    private static final String TPM_RESERVATION_ID = "test-tpm-reservation";
    private static final long TPM_LIMIT = 10000L;
    private static final long ESTIMATED_TOKENS = 100L;

    @BeforeEach
    void setUp() {

        virtualKey = new VirtualKey();
        virtualKey.setId(1L);
        virtualKey.setMonthlyBudgetUsd(new BigDecimal("50.00"));
        virtualKey.setTpmLimit(TPM_LIMIT);
        virtualKey.setAllowedModels(List.of("test-model"));

        context = new GatewayRequestContext(
                virtualKey,
                "test-request-123"
        );

        ChatMessageRequest message = new ChatMessageRequest();
        message.setRole("user");
        message.setContent("What is Kubernetes?");

        chatRequest = org.mockito.Mockito.mock(
                ChatCompletionRequest.class
        );

        when(chatRequest.getModel()).thenReturn("test-model");
        when(chatRequest.getMessages()).thenReturn(List.of(message));

        estimatedCost = new BigDecimal("0.004008");

        when(budgetService.reserveBudget(
                any(VirtualKey.class),
                any(BigDecimal.class)
        )).thenReturn(true);

        testEmbedding = List.of(0.1, 0.2, 0.3);

        providerResponse = new ProviderResponse(
                "Mock response",
                4L,
                500L
        );

        executionResult = new ProviderExecutionResult(
                providerResponse,
                "mock-provider-a",
                false
        );

        when(modelAliasResolver.resolve("test-model"))
                .thenReturn("test-model");

        when(modelRouter.getProviderName("test-model"))
                .thenReturn("mock-provider-a");

        when(costEstimationService.estimateCost(
                chatRequest,
                "test-model"
        )).thenReturn(estimatedCost);

        // TPM estimation used by ChatCompletionService.
        when(costEstimationService.estimateTotalTokens(chatRequest))
                .thenReturn(ESTIMATED_TOKENS);

        // Default TPM reservation behavior.
        when(tokenRateLimitService.reserveTokens(
                anyString(),
                eq(TPM_LIMIT),
                eq(ESTIMATED_TOKENS)
        )).thenReturn(TPM_RESERVATION_ID);

        // Default behavior: semantic cache miss.
        when(semanticCacheService.lookup(
                any(VirtualKey.class),
                eq("test-model"),
                anyString()
        )).thenReturn(
                new SemanticCacheService.CacheLookup(
                        Optional.empty(),
                        testEmbedding
                )
        );
    }

    @Test
    void complete_shouldReturnMockResponseWhenBudgetIsAvailable() {

        when(budgetService.reserveBudget(
                virtualKey,
                estimatedCost
        )).thenReturn(true);

        when(providerRouter.complete(
                eq("mock-provider-a"),
                eq("test-model"),
                any(ProviderRequest.class)
        )).thenReturn(executionResult);

        when(modelPricingService.calculateCost(
                "test-model",
                "mock-provider-a",
                4L,
                500L
        )).thenReturn(estimatedCost);

        ChatCompletionResponse response =
                chatCompletionService.complete(
                        chatRequest,
                        context
                );

        assertNotNull(response);
        assertEquals("Mock response", response.getContent());
        assertEquals("mock-provider-a", response.getProvider());
        assertFalse(response.isCached());
        assertEquals(estimatedCost, response.getCostUsd());

        verify(modelAliasResolver).resolve("test-model");

        verify(semanticCacheService).lookup(
                virtualKey,
                "test-model",
                "user: What is Kubernetes?"
        );

        verify(costEstimationService).estimateCost(
                chatRequest,
                "test-model"
        );

        verify(costEstimationService).estimateTotalTokens(chatRequest);

        verify(tokenRateLimitService).reserveTokens(
                "1",
                TPM_LIMIT,
                ESTIMATED_TOKENS
        );

        verify(budgetService).reserveBudget(
                virtualKey,
                estimatedCost
        );

        verify(modelRouter).getProviderName("test-model");

        verify(providerRouter).complete(
                eq("mock-provider-a"),
                eq("test-model"),
                any(ProviderRequest.class)
        );

        verify(modelPricingService).calculateCost(
                "test-model",
                "mock-provider-a",
                4L,
                500L
        );

        // Actual provider usage: 4 input + 500 output tokens.
        verify(tokenRateLimitService).reconcileTokens(
                "1",
                TPM_RESERVATION_ID,
                504L
        );

        verify(usageService).recordUsage(
                eq(virtualKey),
                eq("test-request-123"),
                eq("test-model"),
                eq(4L),
                eq(500L),
                eq(estimatedCost),
                eq("mock-provider-a"),
                eq(false),
                eq(false),
                eq("SUCCESS"),
                any(Long.class),
                eq("test-model"),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull()
        );

        verify(semanticCacheService).saveResponse(
                eq(virtualKey),
                eq("test-model"),
                eq("user: What is Kubernetes?"),
                eq(testEmbedding),
                eq("Mock response")
        );
    }

    @Test
    void complete_shouldReturnCachedResponseWithoutCallingProvider() {

        when(semanticCacheService.lookup(
                virtualKey,
                "test-model",
                "user: What is Kubernetes?"
        )).thenReturn(
                new SemanticCacheService.CacheLookup(
                        Optional.of("Cached Kubernetes explanation"),
                        testEmbedding
                )
        );

        ChatCompletionResponse response =
                chatCompletionService.complete(
                        chatRequest,
                        context
                );

        assertNotNull(response);
        assertEquals(
                "Cached Kubernetes explanation",
                response.getContent()
        );

        assertEquals("semantic-cache", response.getProvider());
        assertTrue(response.isCached());
        assertFalse(response.isFallback());
        assertEquals(BigDecimal.ZERO, response.getCostUsd());

        // Cache hit must bypass budget, TPM and provider execution.
        verify(budgetService, never()).reserveBudget(
                any(),
                any()
        );

        verify(tokenRateLimitService, never()).reserveTokens(
                anyString(),
                any(Long.class),
                any(Long.class)
        );

        verify(providerRouter, never()).complete(
                any(),
                any(),
                any()
        );

        verify(usageService).recordUsage(
                eq(virtualKey),
                eq("test-request-123"),
                eq("test-model"),
                eq(0L),
                eq(0L),
                eq(BigDecimal.ZERO),
                eq("semantic-cache"),
                eq(true),
                eq(false),
                eq("SUCCESS"),
                any(Long.class),
                eq("test-model"),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull()
        );

        verify(semanticCacheService, never()).saveResponse(
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void complete_shouldThrowExceptionWhenBudgetIsInsufficient() {

        when(budgetService.reserveBudget(
                virtualKey,
                estimatedCost
        )).thenReturn(false);

        assertThrows(
                BudgetExceededException.class,
                () -> chatCompletionService.complete(
                        chatRequest,
                        context
                )
        );

        verify(modelAliasResolver).resolve("test-model");

        verify(semanticCacheService).lookup(
                virtualKey,
                "test-model",
                "user: What is Kubernetes?"
        );

        verify(costEstimationService).estimateCost(
                chatRequest,
                "test-model"
        );

        // TPM reservation is released when budget reservation fails.
        verify(tokenRateLimitService).reserveTokens(
                "1",
                TPM_LIMIT,
                ESTIMATED_TOKENS
        );

        verify(tokenRateLimitService).releaseReservation(
                "1",
                TPM_RESERVATION_ID
        );

        verify(budgetService).reserveBudget(
                virtualKey,
                estimatedCost
        );

        verify(modelRouter, never()).getProviderName(any());

        verify(providerRouter, never()).complete(
                any(),
                any(),
                any()
        );

        verify(usageService).recordUsage(
                eq(virtualKey),
                eq("test-request-123"),
                eq("test-model"),
                eq(0L),
                eq(0L),
                eq(BigDecimal.ZERO),
                eq("gateway"),
                eq(false),
                eq(false),
                eq("BUDGET_EXCEEDED"),
                any(Long.class),
                eq("test-model"),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull()
        );

        verify(semanticCacheService, never()).saveResponse(
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void stream_shouldStreamChunksAndRecordUsageWhenBudgetIsAvailable() {

        when(budgetService.reserveBudget(
                virtualKey,
                estimatedCost
        )).thenReturn(true);

        ProviderStreamResult streamUsage =
                new ProviderStreamResult(20L, 50L);

        ProviderStreamExecutionResult streamExecutionResult =
                new ProviderStreamExecutionResult(
                        streamUsage,
                        "mock-provider-a",
                        false
                );

        BigDecimal actualCost = new BigDecimal("0.000440");

        when(modelPricingService.calculateCost(
                "test-model",
                "mock-provider-a",
                20L,
                50L
        )).thenReturn(actualCost);

        List<String> receivedChunks = new ArrayList<>();

        when(providerRouter.stream(
                eq("mock-provider-a"),
                eq("test-model"),
                any(ProviderRequest.class),
                any(),
                any()
        )).thenAnswer(invocation -> {

            Consumer<String> consumer = invocation.getArgument(3);

            consumer.accept("Hello ");
            consumer.accept("from Prism!");

            return streamExecutionResult;
        });

        ProviderStreamExecutionResult result =
                chatCompletionService.stream(
                        chatRequest,
                        context,
                        receivedChunks::add
                );

        assertNotNull(result);

        assertEquals(
                List.of("Hello ", "from Prism!"),
                receivedChunks
        );

        assertEquals(
                "mock-provider-a",
                result.providerName()
        );

        assertFalse(result.fallbackUsed());

        verify(costEstimationService).estimateTotalTokens(chatRequest);

        verify(tokenRateLimitService).reserveTokens(
                "1",
                TPM_LIMIT,
                ESTIMATED_TOKENS
        );

        verify(modelPricingService).calculateCost(
                "test-model",
                "mock-provider-a",
                20L,
                50L
        );

        // Actual streaming usage: 20 input + 50 output tokens.
        verify(tokenRateLimitService).reconcileTokens(
                "1",
                TPM_RESERVATION_ID,
                70L
        );

        verify(usageService).recordUsage(
                eq(virtualKey),
                eq("test-request-123"),
                eq("test-model"),
                eq(20L),
                eq(50L),
                eq(actualCost),
                eq("mock-provider-a"),
                eq(false),
                eq(false),
                eq("SUCCESS"),
                any(Long.class),
                eq("test-model"),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull()
        );

        verify(semanticCacheService).saveResponse(
                eq(virtualKey),
                eq("test-model"),
                eq("user: What is Kubernetes?"),
                eq(testEmbedding),
                eq("Hello from Prism!")
        );
    }

    @Test
    void stream_shouldReturnCachedResponseWithoutCallingProvider() {

        when(semanticCacheService.lookup(
                virtualKey,
                "test-model",
                "user: What is Kubernetes?"
        )).thenReturn(
                new SemanticCacheService.CacheLookup(
                        Optional.of("Cached streaming response"),
                        testEmbedding
                )
        );

        List<String> receivedChunks = new ArrayList<>();

        ProviderStreamExecutionResult result =
                chatCompletionService.stream(
                        chatRequest,
                        context,
                        receivedChunks::add
                );

        assertNotNull(result);

        assertEquals(
                "Cached streaming response",
                String.join("", receivedChunks)
        );

        assertTrue(receivedChunks.size() > 1);

        assertEquals(
                "semantic-cache",
                result.providerName()
        );

        assertFalse(result.fallbackUsed());

        assertEquals(0L, result.usage().inputTokens());
        assertEquals(0L, result.usage().outputTokens());

        verify(providerRouter, never()).stream(
                any(),
                any(),
                any(),
                any(),
                any()
        );

        verify(budgetService, never()).reserveBudget(
                any(),
                any()
        );

        verify(tokenRateLimitService, never()).reserveTokens(
                anyString(),
                any(Long.class),
                any(Long.class)
        );

        verify(usageService).recordUsage(
                eq(virtualKey),
                eq("test-request-123"),
                eq("test-model"),
                eq(0L),
                eq(0L),
                eq(BigDecimal.ZERO),
                eq("semantic-cache"),
                eq(true),
                eq(false),
                eq("SUCCESS"),
                any(Long.class),
                eq("test-model"),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull()
        );

        verify(semanticCacheService, never()).saveResponse(
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void stream_shouldThrowExceptionWhenBudgetIsInsufficient() {

        when(budgetService.reserveBudget(
                virtualKey,
                estimatedCost
        )).thenReturn(false);

        assertThrows(
                BudgetExceededException.class,
                () -> chatCompletionService.stream(
                        chatRequest,
                        context,
                        chunk -> {
                        }
                )
        );

        verify(modelAliasResolver).resolve("test-model");

        verify(semanticCacheService).lookup(
                virtualKey,
                "test-model",
                "user: What is Kubernetes?"
        );

        verify(costEstimationService).estimateCost(
                chatRequest,
                "test-model"
        );

        verify(tokenRateLimitService).reserveTokens(
                "1",
                TPM_LIMIT,
                ESTIMATED_TOKENS
        );

        // TPM reservation must be released after budget rejection.
        verify(tokenRateLimitService).releaseReservation(
                "1",
                TPM_RESERVATION_ID
        );

        verify(budgetService).reserveBudget(
                virtualKey,
                estimatedCost
        );

        verify(modelRouter, never()).getProviderName(any());

        verify(providerRouter, never()).stream(
                any(),
                any(),
                any(),
                any(),
                any()
        );

        verify(usageService).recordUsage(
                eq(virtualKey),
                eq("test-request-123"),
                eq("test-model"),
                eq(0L),
                eq(0L),
                eq(BigDecimal.ZERO),
                eq("gateway"),
                eq(false),
                eq(false),
                eq("BUDGET_EXCEEDED"),
                any(Long.class),
                eq("test-model"),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull()
        );

        verify(semanticCacheService, never()).saveResponse(
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }
}

