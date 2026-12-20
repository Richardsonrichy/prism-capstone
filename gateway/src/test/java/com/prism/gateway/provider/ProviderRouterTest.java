
package com.prism.gateway.provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProviderRouterTest {

    @Mock
    private ProviderAdapter primaryProvider;

    @Mock
    private ProviderAdapter fallbackProvider;

    private ProviderRouter providerRouter;

    private ProviderRequest request;

    private ProviderResponse primaryResponse;

    private ProviderResponse fallbackResponse;

    private ProviderFallbackProperties fallbackProperties;

    @BeforeEach
    void setUp() {

        when(primaryProvider.getProviderName())
                .thenReturn("mock-provider-a");

        fallbackProperties = new ProviderFallbackProperties();

        fallbackProperties.setFallbacks(
                Map.of("test-model", "mock-provider-b")
        );

        providerRouter = new ProviderRouter(
                List.of(primaryProvider, fallbackProvider),
                fallbackProperties
        );

        request = new ProviderRequest(
                "test-model",
                List.of(
                        new ProviderRequest.ProviderMessage(
                                "user",
                                "Explain Kubernetes"
                        )
                )
        );

        primaryResponse = new ProviderResponse(
                "Response from Provider A",
                20,
                50
        );

        fallbackResponse = new ProviderResponse(
                "Response from Provider B",
                25,
                60
        );
    }

    // Existing non-streaming tests.

    @Test
    void shouldReturnPrimaryResponseWithoutFallback() {

        when(primaryProvider.complete(request))
                .thenReturn(primaryResponse);

        ProviderExecutionResult result =
                providerRouter.complete(
                        "mock-provider-a",
                        "test-model",
                        request
                );

        assertEquals(primaryResponse, result.response());

        assertEquals(
                "mock-provider-a",
                result.providerName()
        );

        assertFalse(result.fallbackUsed());

        verify(primaryProvider, times(1)).complete(request);

        verify(fallbackProvider, never()).complete(request);
    }

    @Test
    void shouldRetryPrimaryAndUseFallbackWhenPrimaryFails() {

        when(fallbackProvider.getProviderName())
                .thenReturn("mock-provider-b");

        ProviderCallException primaryFailure =
                new ProviderCallException(
                        "Provider A unavailable",
                        true
                );

        doThrow(primaryFailure)
                .when(primaryProvider)
                .complete(request);

        when(fallbackProvider.complete(request))
                .thenReturn(fallbackResponse);

        ProviderExecutionResult result =
                providerRouter.complete(
                        "mock-provider-a",
                        "test-model",
                        request
                );

        assertEquals(fallbackResponse, result.response());

        assertEquals(
                "mock-provider-b",
                result.providerName()
        );

        assertTrue(result.fallbackUsed());

        verify(primaryProvider, times(3)).complete(request);

        verify(fallbackProvider, times(1)).complete(request);
    }

    @Test
    void shouldNotRetryOrFallbackForNonRetryableException() {

        ProviderCallException primaryFailure =
                new ProviderCallException(
                        "Invalid provider API key",
                        false
                );

        doThrow(primaryFailure)
                .when(primaryProvider)
                .complete(request);

        ProviderCallException thrown =
                assertThrows(
                        ProviderCallException.class,
                        () -> providerRouter.complete(
                                "mock-provider-a",
                                "test-model",
                                request
                        )
                );

        assertSame(primaryFailure, thrown);

        verify(primaryProvider, times(1)).complete(request);

        verify(fallbackProvider, never()).complete(request);
    }

    @Test
    void shouldThrowExceptionWhenFallbackIsNotConfigured() {

        fallbackProperties.setFallbacks(Map.of());

        ProviderCallException primaryFailure =
                new ProviderCallException(
                        "Provider A unavailable",
                        true
                );

        doThrow(primaryFailure)
                .when(primaryProvider)
                .complete(request);

        ProviderCallException thrown =
                assertThrows(
                        ProviderCallException.class,
                        () -> providerRouter.complete(
                                "mock-provider-a",
                                "test-model",
                                request
                        )
                );

        assertSame(primaryFailure, thrown);

        verify(primaryProvider, times(3)).complete(request);

        verify(fallbackProvider, never()).complete(request);
    }

    @Test
    void shouldThrowFallbackExceptionWhenBothProvidersFail() {

        when(fallbackProvider.getProviderName())
                .thenReturn("mock-provider-b");

        ProviderCallException primaryFailure =
                new ProviderCallException(
                        "Provider A unavailable",
                        true
                );

        ProviderCallException fallbackFailure =
                new ProviderCallException(
                        "Provider B unavailable",
                        true
                );

        doThrow(primaryFailure)
                .when(primaryProvider)
                .complete(request);

        doThrow(fallbackFailure)
                .when(fallbackProvider)
                .complete(request);

        ProviderCallException thrown =
                assertThrows(
                        ProviderCallException.class,
                        () -> providerRouter.complete(
                                "mock-provider-a",
                                "test-model",
                                request
                        )
                );

        assertSame(fallbackFailure, thrown);

        verify(primaryProvider, times(3)).complete(request);

        verify(fallbackProvider, times(3)).complete(request);
    }

    // New streaming tests.

    @Test
    void shouldStreamChunksFromPrimaryProvider() {

        doAnswer(invocation -> {

            Consumer<String> consumer =
                    invocation.getArgument(1);

            consumer.accept("Hello ");
            consumer.accept("from ");
            consumer.accept("Prism!");

            return null;

        }).when(primaryProvider).stream(
                eq(request),
                any()
        );

        List<String> receivedChunks = new ArrayList<>();

        providerRouter.stream(
                "mock-provider-a",
                "test-model",
                request,
                receivedChunks::add
        );

        assertEquals(
                List.of("Hello ", "from ", "Prism!"),
                receivedChunks
        );

        verify(primaryProvider, times(1))
                .stream(eq(request), any());

        verify(fallbackProvider, never())
                .stream(eq(request), any());
    }

    @Test
    void shouldUseFallbackWhenPrimaryFailsBeforeSendingChunks() {

        when(fallbackProvider.getProviderName())
                .thenReturn("mock-provider-b");

        ProviderCallException primaryFailure =
                new ProviderCallException(
                        "Provider A unavailable",
                        true
                );

        doThrow(primaryFailure)
                .when(primaryProvider)
                .stream(eq(request), any());

        doAnswer(invocation -> {

            Consumer<String> consumer =
                    invocation.getArgument(1);

            consumer.accept("Fallback ");
            consumer.accept("response");

            return null;

        }).when(fallbackProvider).stream(
                eq(request),
                any()
        );

        List<String> receivedChunks = new ArrayList<>();

        providerRouter.stream(
                "mock-provider-a",
                "test-model",
                request,
                receivedChunks::add
        );

        assertEquals(
                List.of("Fallback ", "response"),
                receivedChunks
        );

        verify(primaryProvider, times(3))
                .stream(eq(request), any());

        verify(fallbackProvider, times(1))
                .stream(eq(request), any());
    }

    @Test
    void shouldNotUseFallbackWhenPrimaryFailsAfterSendingChunks() {

        ProviderCallException primaryFailure =
                new ProviderCallException(
                        "Provider A failed during streaming",
                        true
                );

        doAnswer(invocation -> {

            Consumer<String> consumer =
                    invocation.getArgument(1);

            consumer.accept("Partial ");

            throw primaryFailure;

        }).when(primaryProvider).stream(
                eq(request),
                any()
        );

        List<String> receivedChunks = new ArrayList<>();

        ProviderCallException thrown =
                assertThrows(
                        ProviderCallException.class,
                        () -> providerRouter.stream(
                                "mock-provider-a",
                                "test-model",
                                request,
                                receivedChunks::add
                        )
                );

        assertSame(primaryFailure, thrown);

        assertEquals(
                List.of("Partial "),
                receivedChunks
        );

        verify(primaryProvider, times(1))
                .stream(eq(request), any());

        verify(fallbackProvider, never())
                .stream(eq(request), any());
    }
}

