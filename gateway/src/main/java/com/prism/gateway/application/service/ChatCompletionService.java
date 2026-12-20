
package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.ChatCompletionRequest;
import com.prism.gateway.api.dto.ChatCompletionResponse;
import com.prism.gateway.application.context.GatewayRequestContext;
import com.prism.gateway.application.exception.BudgetExceededException;
import com.prism.gateway.application.exception.ModelNotAllowedException;
import com.prism.gateway.application.exception.TokenRateLimitExceededException;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.provider.ProviderRouter;
import com.prism.gateway.provider.ProviderRequest;
import com.prism.gateway.provider.ProviderResponse;
import com.prism.gateway.provider.ProviderExecutionResult;
import com.prism.gateway.provider.ProviderStreamExecutionResult;
import com.prism.gateway.provider.ProviderStreamResult;
import com.prism.gateway.provider.ModelRouter;
import com.prism.gateway.provider.ModelAliasResolver;
import com.prism.gateway.provider.ProviderStreamMetadata;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.function.Consumer;

@Service
public class ChatCompletionService {

    private final BudgetService budgetService;
    private final CostEstimationService costEstimationService;
    private final UsageService usageService;
    private final ProviderRouter providerRouter;
    private final ModelPricingService modelPricingService;
    private final ModelRouter modelRouter;
    private final ModelAliasResolver modelAliasResolver;
    private final PromptComplexityClassifier promptComplexityClassifier;
    private final SemanticCacheService semanticCacheService;
    private final TokenRateLimitService tokenRateLimitService;

    public ChatCompletionService(
            BudgetService budgetService,
            CostEstimationService costEstimationService,
            UsageService usageService,
            ProviderRouter providerRouter,
            ModelPricingService modelPricingService,
            ModelRouter modelRouter,
            ModelAliasResolver modelAliasResolver,
            PromptComplexityClassifier promptComplexityClassifier,
            SemanticCacheService semanticCacheService,
            TokenRateLimitService tokenRateLimitService) {

        this.budgetService = budgetService;
        this.costEstimationService = costEstimationService;
        this.usageService = usageService;
        this.providerRouter = providerRouter;
        this.modelPricingService = modelPricingService;
        this.modelRouter = modelRouter;
        this.modelAliasResolver = modelAliasResolver;
        this.promptComplexityClassifier = promptComplexityClassifier;
        this.semanticCacheService = semanticCacheService;
        this.tokenRateLimitService = tokenRateLimitService;
    }

    /**
     * Non-streaming chat completion.
     */
    public ChatCompletionResponse complete(
            ChatCompletionRequest chatRequest,
            GatewayRequestContext context) {

        long startTime = System.nanoTime();

        VirtualKey virtualKey = context.getVirtualKey();

        // Step 1: Resolve model and validate permissions.
        String resolvedModel =
                resolveRequestedModel(chatRequest, virtualKey, context);

        // Step 2: Build cache prompt.
        String cachePrompt = buildCachePrompt(chatRequest);

        // Step 3: Search semantic cache.
        SemanticCacheService.CacheLookup cacheLookup =
                semanticCacheService.lookup(
                        virtualKey,
                        resolvedModel,
                        cachePrompt);

        Optional<String> cachedResponse = cacheLookup.response();

        // Step 4: Return cache hit without consuming TPM.
        if (cachedResponse.isPresent()) {

            recordRequest(
                    context, virtualKey, context.getRequestId(),
                    resolvedModel, 0, 0, BigDecimal.ZERO,
                    "semantic-cache", true, false,
                    "SUCCESS", elapsedMillis(startTime));

            return new ChatCompletionResponse(
                    context.getRequestId(),
                    resolvedModel,
                    cachedResponse.get(),
                    "semantic-cache",
                    true,
                    false,
                    BigDecimal.ZERO,
                    0,
                    0);
        }

        // Step 5: Estimate cost and token consumption.
        BigDecimal estimatedCost =
                costEstimationService.estimateCost(
                        chatRequest, resolvedModel);

        long estimatedTokens =
                costEstimationService.estimateTotalTokens(chatRequest);

        // Step 6: Reserve TPM capacity.
        String tpmReservationId = reserveTpmTokens(
                virtualKey,
                context,
                resolvedModel,
                estimatedTokens,
                startTime);

        // Step 7: Build provider request.
        ProviderRequest providerRequest =
                buildProviderRequest(chatRequest, resolvedModel);

        // Step 8: Reserve monthly budget.
        boolean budgetReserved =
                budgetService.reserveBudget(virtualKey, estimatedCost);

        if (!budgetReserved) {

            tokenRateLimitService.releaseReservation(
                    virtualKey.getId().toString(),
                    tpmReservationId);

            recordRequest(
                    context, virtualKey, context.getRequestId(),
                    resolvedModel, 0, 0, BigDecimal.ZERO,
                    "gateway", false, false,
                    "BUDGET_EXCEEDED", elapsedMillis(startTime));

            throw new BudgetExceededException(
                    "Monthly budget exceeded for this virtual key");
        }

        // Step 9: Execute provider request.
        String primaryProviderName = "gateway";
        ProviderExecutionResult executionResult;

        try {

            primaryProviderName =
                    modelRouter.getProviderName(resolvedModel);

            executionResult = providerRouter.complete(
                    primaryProviderName,
                    resolvedModel,
                    providerRequest);

        } catch (RuntimeException exception) {

            try {
                recordRequest(
                        context, virtualKey, context.getRequestId(),
                        resolvedModel, 0, 0, BigDecimal.ZERO,
                        primaryProviderName, false, false,
                        "FAILED", elapsedMillis(startTime));
            } finally {
                budgetService.releaseReservation(
                        virtualKey, estimatedCost);

                tokenRateLimitService.releaseReservation(
                        virtualKey.getId().toString(),
                        tpmReservationId);
            }

            throw exception;
        }

        ProviderResponse providerResponse =
                executionResult.response();

        String actualProviderName =
                executionResult.providerName();

        // Step 10: Calculate actual token usage and cost.
        long actualTokens = Math.addExact(
                providerResponse.inputTokens(),
                providerResponse.outputTokens());

        BigDecimal actualCost = modelPricingService.calculateCost(
                resolvedModel,
                actualProviderName,
                providerResponse.inputTokens(),
                providerResponse.outputTokens());

        // Step 11: Record successful execution.
        recordRequest(
                context,
                virtualKey,
                context.getRequestId(),
                resolvedModel,
                providerResponse.inputTokens(),
                providerResponse.outputTokens(),
                actualCost,
                actualProviderName,
                false,
                executionResult.fallbackUsed(),
                "SUCCESS",
                elapsedMillis(startTime));

        // Step 12: Reconcile TPM using actual provider usage.
        tokenRateLimitService.reconcileTokens(
                virtualKey.getId().toString(),
                tpmReservationId,
                actualTokens);

        // Release estimated monthly budget reservation.
        budgetService.releaseReservation(virtualKey, estimatedCost);

        // Step 13: Save successful response in semantic cache.
        if (!executionResult.fallbackUsed()) {

            semanticCacheService.saveResponse(
                    virtualKey,
                    resolvedModel,
                    cachePrompt,
                    cacheLookup.embedding(),
                    providerResponse.content());
        }

        return new ChatCompletionResponse(
                context.getRequestId(),
                resolvedModel,
                providerResponse.content(),
                actualProviderName,
                false,
                executionResult.fallbackUsed(),
                actualCost,
                providerResponse.inputTokens(),
                providerResponse.outputTokens());
    }

    /**
     * Backward-compatible streaming method.
     */
    public ProviderStreamExecutionResult stream(
            ChatCompletionRequest chatRequest,
            GatewayRequestContext context,
            Consumer<String> chunkConsumer) {

        return stream(
                chatRequest,
                context,
                chunkConsumer,
                metadata -> {
                    // No metadata callback required for legacy callers.
                });
    }

    /**
     * Streaming chat completion with provider metadata.
     */
    public ProviderStreamExecutionResult stream(
            ChatCompletionRequest chatRequest,
            GatewayRequestContext context,
            Consumer<String> chunkConsumer,
            Consumer<ProviderStreamMetadata> metadataConsumer) {

        long startTime = System.nanoTime();

        VirtualKey virtualKey = context.getVirtualKey();

        // Step 1: Resolve model and validate permissions.
        String resolvedModel =
                resolveRequestedModel(chatRequest, virtualKey, context);

        // Step 2: Build cache prompt.
        String cachePrompt = buildCachePrompt(chatRequest);

        // Step 3: Search semantic cache.
        SemanticCacheService.CacheLookup cacheLookup =
                semanticCacheService.lookup(
                        virtualKey,
                        resolvedModel,
                        cachePrompt);

        Optional<String> cachedResponse = cacheLookup.response();

        // Step 4: Handle cache hit without consuming TPM.
        if (cachedResponse.isPresent()) {

            metadataConsumer.accept(
                    new ProviderStreamMetadata(
                            "semantic-cache",
                            true,
                            false,
                            BigDecimal.ZERO));

            String cachedContent = cachedResponse.get();

            int chunkSize = 20;
            int start = 0;

            while (start < cachedContent.length()) {

                int remainingCodePoints =
                        cachedContent.codePointCount(
                                start, cachedContent.length());

                int charactersToTake =
                        Math.min(chunkSize, remainingCodePoints);

                int end = cachedContent.offsetByCodePoints(
                        start, charactersToTake);

                String chunk = cachedContent.substring(start, end);

                chunkConsumer.accept(chunk);

                start = end;
            }

            recordRequest(
                    context, virtualKey, context.getRequestId(),
                    resolvedModel, 0, 0, BigDecimal.ZERO,
                    "semantic-cache", true, false,
                    "SUCCESS", elapsedMillis(startTime));

            return new ProviderStreamExecutionResult(
                    new ProviderStreamResult(0, 0),
                    "semantic-cache",
                    false);
        }

        // Step 5: Estimate cost and tokens.
        BigDecimal estimatedCost =
                costEstimationService.estimateCost(
                        chatRequest, resolvedModel);

        long estimatedTokens =
                costEstimationService.estimateTotalTokens(chatRequest);

        // Step 6: Reserve TPM capacity.
        String tpmReservationId = reserveTpmTokens(
                virtualKey,
                context,
                resolvedModel,
                estimatedTokens,
                startTime);

        // Step 7: Build provider request.
        ProviderRequest providerRequest =
                buildProviderRequest(chatRequest, resolvedModel);

        // Step 8: Reserve monthly budget.
        boolean budgetReserved =
                budgetService.reserveBudget(virtualKey, estimatedCost);

        if (!budgetReserved) {

            tokenRateLimitService.releaseReservation(
                    virtualKey.getId().toString(),
                    tpmReservationId);

            recordRequest(
                    context, virtualKey, context.getRequestId(),
                    resolvedModel, 0, 0, BigDecimal.ZERO,
                    "gateway", false, false,
                    "BUDGET_EXCEEDED", elapsedMillis(startTime));

            throw new BudgetExceededException(
                    "Monthly budget exceeded for this virtual key");
        }

        // Step 9: Resolve provider.
        String primaryProviderName = "gateway";

        // Capture chunks while forwarding them.
        StringBuilder streamedContent = new StringBuilder();

        Consumer<String> capturingConsumer = chunk -> {
            streamedContent.append(chunk);
            chunkConsumer.accept(chunk);
        };

        // Step 10: Execute streaming request.
        ProviderStreamExecutionResult executionResult;

        try {

            primaryProviderName =
                    modelRouter.getProviderName(resolvedModel);

            executionResult = providerRouter.stream(
                    primaryProviderName,
                    resolvedModel,
                    providerRequest,
                    capturingConsumer,
                    metadata -> metadataConsumer.accept(
                            new ProviderStreamMetadata(
                                    metadata.providerName(),
                                    false,
                                    metadata.fallbackUsed(),
                                    estimatedCost)));

        } catch (RuntimeException exception) {

            try {
                recordRequest(
                        context, virtualKey, context.getRequestId(),
                        resolvedModel, 0, 0, BigDecimal.ZERO,
                        primaryProviderName, false, false,
                        "FAILED", elapsedMillis(startTime));
            } finally {
                budgetService.releaseReservation(
                        virtualKey, estimatedCost);

                tokenRateLimitService.releaseReservation(
                        virtualKey.getId().toString(),
                        tpmReservationId);
            }

            throw exception;
        }

        // Step 11: Get actual provider token usage.
        ProviderStreamResult usage = executionResult.usage();

        long actualTokens = Math.addExact(
                usage.inputTokens(),
                usage.outputTokens());

        // Step 12: Calculate actual cost.
        BigDecimal actualCost = modelPricingService.calculateCost(
                resolvedModel,
                executionResult.providerName(),
                usage.inputTokens(),
                usage.outputTokens());

        // Step 13: Record successful execution.
        recordRequest(
                context,
                virtualKey,
                context.getRequestId(),
                resolvedModel,
                usage.inputTokens(),
                usage.outputTokens(),
                actualCost,
                executionResult.providerName(),
                false,
                executionResult.fallbackUsed(),
                "SUCCESS",
                elapsedMillis(startTime));

        // Step 14: Reconcile TPM using actual usage.
        tokenRateLimitService.reconcileTokens(
                virtualKey.getId().toString(),
                tpmReservationId,
                actualTokens);

        budgetService.releaseReservation(virtualKey, estimatedCost);

        // Step 15: Save successful response in semantic cache.
        if (!executionResult.fallbackUsed()
                && !streamedContent.isEmpty()) {

            semanticCacheService.saveResponse(
                    virtualKey,
                    resolvedModel,
                    cachePrompt,
                    cacheLookup.embedding(),
                    streamedContent.toString());
        }

        return executionResult;
    }

    /**
     * Reserves estimated tokens against the virtual key's TPM limit.
     */
    private String reserveTpmTokens(
            VirtualKey virtualKey,
            GatewayRequestContext context,
            String resolvedModel,
            long estimatedTokens,
            long startTime) {

        String keyId = virtualKey.getId().toString();

        String reservationId =
                tokenRateLimitService.reserveTokens(
                        keyId,
                        virtualKey.getTpmLimit(),
                        estimatedTokens);

        if (reservationId == null) {

            recordRequest(
                    context,
                    virtualKey,
                    context.getRequestId(),
                    resolvedModel,
                    0,
                    0,
                    BigDecimal.ZERO,
                    "gateway",
                    false,
                    false,
                    "TPM_LIMIT_EXCEEDED",
                    elapsedMillis(startTime));

            throw new TokenRateLimitExceededException(
                    "Token per minute limit exceeded for this virtual key");
        }

        return reservationId;
    }

    /**
     * Records request usage and operational metadata.
     */
    private void recordRequest(
            GatewayRequestContext context,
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
            Long latencyMs) {

        usageService.recordUsage(
                virtualKey,
                requestId,
                model,
                inputTokens,
                outputTokens,
                costUsd,
                providerName,
                cacheHit,
                fallbackUsed,
                status,
                latencyMs,
                context.getRequestedModel(),
                context.getRoutingTier(),
                context.getRoutingReason());
    }

    /**
     * Calculates elapsed time in milliseconds.
     */
    private long elapsedMillis(long startTime) {
        return (System.nanoTime() - startTime) / 1_000_000;
    }

    /**
     * Resolves the requested model and validates the virtual key allowlist.
     */
    private String resolveRequestedModel(
            ChatCompletionRequest chatRequest,
            VirtualKey virtualKey,
            GatewayRequestContext context) {

        String originalModel = chatRequest.getModel();
        String requestedModel = originalModel;
        String routingTier = null;
        String routingReason = null;

        if ("auto".equalsIgnoreCase(originalModel)) {

            requestedModel =
                    promptComplexityClassifier.classify(chatRequest);

            routingTier = requestedModel;

            routingReason =
                    "Heuristic complexity classifier selected "
                            + routingTier
                            + " based on prompt complexity signals.";
        }

        context.setRoutingDecision(
                originalModel, routingTier, routingReason);

        boolean allowed = false;

        if (requestedModel != null
                && virtualKey.getAllowedModels() != null) {

            for (String allowedModel : virtualKey.getAllowedModels()) {

                if (allowedModel != null
                        && allowedModel.equalsIgnoreCase(requestedModel)) {

                    allowed = true;
                    break;
                }
            }
        }

        if (!allowed) {
            throw new ModelNotAllowedException(
                    "Model '" + requestedModel
                            + "' is not allowed for this virtual key");
        }

        return modelAliasResolver.resolve(requestedModel);
    }

    /**
     * Builds a consistent prompt containing all conversation messages.
     */
    private String buildCachePrompt(
            ChatCompletionRequest chatRequest) {

        return chatRequest.getMessages().stream()
                .map(message ->
                        message.getRole() + ": " + message.getContent())
                .reduce((first, second) -> first + "\n" + second)
                .orElse("");
    }

    /**
     * Builds the provider request.
     */
    private ProviderRequest buildProviderRequest(
            ChatCompletionRequest chatRequest,
            String resolvedModel) {

        return new ProviderRequest(
                resolvedModel,
                chatRequest.getMessages().stream()
                        .map(message ->
                                new ProviderRequest.ProviderMessage(
                                        message.getRole(),
                                        message.getContent()))
                        .toList());
    }
}
