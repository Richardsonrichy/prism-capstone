
package com.prism.gateway.provider;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

@Service
public class ProviderRouter {

    private static final int MAX_ATTEMPTS = 3;
    private static final long BASE_DELAY_MS = 200;

    private final List<ProviderAdapter> providers;
    private final ProviderFallbackProperties fallbackProperties;

    public ProviderRouter(
            List<ProviderAdapter> providers,
            ProviderFallbackProperties fallbackProperties
    ) {
        this.providers = providers;
        this.fallbackProperties = fallbackProperties;
    }

    public ProviderAdapter getProvider(String providerName) {

        for (ProviderAdapter provider : providers) {

            if (provider.getProviderName().equalsIgnoreCase(providerName)) {
                return provider;
            }
        }

        throw new IllegalArgumentException(
                "Provider not found: " + providerName
        );
    }

    // Non-streaming implementation.
    public ProviderExecutionResult complete(
            String primaryProviderName,
            String model,
            ProviderRequest request
    ) {

        try {

            ProviderResponse response =
                    executeWithRetry(primaryProviderName, request);

            return new ProviderExecutionResult(
                    response,
                    primaryProviderName,
                    false
            );

        } catch (ProviderCallException primaryException) {

            if (!primaryException.isRetryable()) {
                throw primaryException;
            }

            Map<String, String> fallbacks =
                    fallbackProperties.getFallbacks();

            String fallbackProviderName =
                    fallbacks == null ? null : fallbacks.get(model);

            if (fallbackProviderName == null
                    || fallbackProviderName.isBlank()) {
                throw primaryException;
            }

            if (fallbackProviderName.equalsIgnoreCase(primaryProviderName)) {
                throw primaryException;
            }

            ProviderResponse fallbackResponse =
                    executeWithRetry(fallbackProviderName, request);

            return new ProviderExecutionResult(
                    fallbackResponse,
                    fallbackProviderName,
                    true
            );
        }
    }

    // Existing streaming method retained for compatibility.
    public ProviderStreamExecutionResult stream(
            String primaryProviderName,
            String model,
            ProviderRequest request,
            Consumer<String> chunkConsumer
    ) {

        return stream(
                primaryProviderName,
                model,
                request,
                chunkConsumer,
                metadata -> {
                }
        );
    }

    // Streaming implementation with provider metadata callback.
    public ProviderStreamExecutionResult stream(
            String primaryProviderName,
            String model,
            ProviderRequest request,
            Consumer<String> chunkConsumer,
            Consumer<ProviderStreamMetadata> metadataConsumer
    ) {

        AtomicBoolean chunksSent = new AtomicBoolean(false);

        try {

            ProviderStreamResult usage =
                    executeStreamWithRetry(
                            primaryProviderName,
                            request,
                            chunkConsumer,
                            chunksSent,
                            metadataConsumer,
                            false
                    );

            return new ProviderStreamExecutionResult(
                    usage,
                    primaryProviderName,
                    false
            );

        } catch (ProviderCallException primaryException) {

            // Do not switch providers after partial output.
            if (chunksSent.get()) {
                throw primaryException;
            }

            if (!primaryException.isRetryable()) {
                throw primaryException;
            }

            Map<String, String> fallbacks =
                    fallbackProperties.getFallbacks();

            String fallbackProviderName =
                    fallbacks == null ? null : fallbacks.get(model);

            if (fallbackProviderName == null
                    || fallbackProviderName.isBlank()) {
                throw primaryException;
            }

            if (fallbackProviderName.equalsIgnoreCase(primaryProviderName)) {
                throw primaryException;
            }

            // No chunks were sent, so fallback is safe.
            ProviderStreamResult fallbackUsage =
                    executeStreamWithRetry(
                            fallbackProviderName,
                            request,
                            chunkConsumer,
                            chunksSent,
                            metadataConsumer,
                            true
                    );

            return new ProviderStreamExecutionResult(
                    fallbackUsage,
                    fallbackProviderName,
                    true
            );
        }
    }

    private ProviderStreamResult executeStreamWithRetry(
            String providerName,
            ProviderRequest request,
            Consumer<String> chunkConsumer,
            AtomicBoolean chunksSent,
            Consumer<ProviderStreamMetadata> metadataConsumer,
            boolean fallbackUsed
    ) {

        ProviderAdapter provider = getProvider(providerName);

        ProviderCallException lastException = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            try {

                // Notify the service before provider streaming begins.
                metadataConsumer.accept(
                        new ProviderStreamMetadata(
                                providerName,
                                false,
                                fallbackUsed,
                                null
                        )
                );

                return provider.stream(request, chunk -> {

                    chunksSent.set(true);

                    chunkConsumer.accept(chunk);
                });

            } catch (ProviderCallException exception) {

                // Never retry after sending partial output.
                if (chunksSent.get()) {
                    throw exception;
                }

                if (!exception.isRetryable()) {
                    throw exception;
                }

                lastException = exception;

                if (attempt == MAX_ATTEMPTS) {
                    break;
                }

                long delay =
                        BASE_DELAY_MS * (1L << (attempt - 1));

                try {

                    Thread.sleep(delay);

                } catch (InterruptedException interruptedException) {

                    Thread.currentThread().interrupt();

                    throw new ProviderCallException(
                            "Provider streaming retry interrupted",
                            false,
                            interruptedException
                    );
                }
            }
        }

        throw lastException;
    }

    // Non-streaming retry implementation.
    private ProviderResponse executeWithRetry(
            String providerName,
            ProviderRequest request
    ) {

        ProviderAdapter provider = getProvider(providerName);

        ProviderCallException lastException = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            try {

                return provider.complete(request);

            } catch (ProviderCallException exception) {

                if (!exception.isRetryable()) {
                    throw exception;
                }

                lastException = exception;

                if (attempt == MAX_ATTEMPTS) {
                    break;
                }

                long delay =
                        BASE_DELAY_MS * (1L << (attempt - 1));

                try {

                    Thread.sleep(delay);

                } catch (InterruptedException interruptedException) {

                    Thread.currentThread().interrupt();

                    throw new ProviderCallException(
                            "Provider retry interrupted",
                            false,
                            interruptedException
                    );
                }
            }
        }

        throw lastException;
    }
}
