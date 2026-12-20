

package com.prism.gateway.api;

import com.prism.gateway.api.dto.ChatCompletionRequest;
import com.prism.gateway.api.dto.ChatCompletionResponse;
import com.prism.gateway.application.context.GatewayRequestContext;
import com.prism.gateway.application.exception.BudgetExceededException;
import com.prism.gateway.application.service.ChatCompletionService;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.VirtualKeyRepository;
import com.prism.gateway.infrastructure.security.ApiKeyHasher;
import com.prism.gateway.provider.ProviderStreamExecutionResult;
import com.prism.gateway.provider.ProviderStreamMetadata;
import com.prism.gateway.provider.ProviderStreamResult;
import org.springframework.test.context.TestPropertySource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
    "prism.admin.token=test-admin-token"
})

@SpringBootTest
@AutoConfigureMockMvc
class VirtualKeyControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VirtualKeyRepository virtualKeyRepository;

    @Autowired
    private ApiKeyHasher apiKeyHasher;

    @MockitoBean
    private ChatCompletionService chatCompletionService;

    @Test
    void createVirtualKey_withBlankName_shouldReturnBadRequest()
            throws Exception {

        String requestJson = """
                {
                    "name": "",
                    "monthlyBudgetUsd": 100.00,
                    "rpmLimit": 60,
                    "tpmLimit": 10000,
                    "cacheEnabled": true,
                    "cacheThreshold": 0.800
                }
                """;

    mockMvc.perform(post("/virtual-keys")
        .header("X-Admin-Token", "test-admin-token")
        .contentType(MediaType.APPLICATION_JSON)
        .content(requestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("VALIDATION_ERROR"))
                .andExpect(header().string("x-prism-provider", "gateway"))
                .andExpect(header().string("x-prism-cache", "miss"))
                .andExpect(header().string("x-prism-fallback", "false"))
                .andExpect(header().exists("x-prism-cost-usd"));
    }

    @Test
    void chatCompletion_withInvalidApiKey_shouldReturnUnauthorized()
            throws Exception {

        String requestJson = """
                {
                    "model": "prism-test-model",
                    "messages": [
                        {
                            "role": "user",
                            "content": "Hello"
                        }
                    ]
                }
                """;

        mockMvc.perform(post("/v1/chat/completions")
                        .header("Authorization", "Bearer invalid-test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Invalid API key"))
                .andExpect(header().string("x-prism-provider", "gateway"))
                .andExpect(header().string("x-prism-cache", "miss"))
                .andExpect(header().string("x-prism-fallback", "false"))
                .andExpect(header().string("x-prism-cost-usd", "0.000000"));
    }

    @Test
    void chatCompletion_withValidApiKey_shouldReachService()
            throws Exception {

        String secretKey =
                "prism-sk-integration-test-" + UUID.randomUUID();

        virtualKeyRepository.save(
                createVirtualKey(secretKey, "integration-test-key")
        );

        ChatCompletionResponse mockResponse =
                new ChatCompletionResponse(
                        "test-request-id",
                        "prism-test-model",
                        "Mock response from provider",
                        "mock-provider-a",
                        false,
                        false
                );

        when(chatCompletionService.complete(
                any(ChatCompletionRequest.class),
                any(GatewayRequestContext.class)))
                .thenReturn(mockResponse);

        String requestJson = """
                {
                    "model": "prism-test-model",
                    "messages": [
                        {
                            "role": "user",
                            "content": "Hello"
                        }
                    ]
                }
                """;

        mockMvc.perform(post("/v1/chat/completions")
                        .header("Authorization", "Bearer " + secretKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value("test-request-id"))
                .andExpect(jsonPath("$.provider").value("mock-provider-a"))
                .andExpect(jsonPath("$.fallback").value(false))
                .andExpect(header().string("x-prism-fallback", "false"));

        verify(chatCompletionService).complete(
                any(ChatCompletionRequest.class),
                any(GatewayRequestContext.class)
        );
    }

    @Test
    void chatCompletion_withStreamingEnabled_shouldReturnSseChunks()
            throws Exception {

        String secretKey =
                "prism-sk-stream-test-" + UUID.randomUUID();

        virtualKeyRepository.save(
                createVirtualKey(secretKey, "stream-test-key")
        );

        /*
         * The controller calls the four-argument stream() method.
         * Therefore, the test must mock that same method.
         */
        doAnswer(invocation -> {

            Consumer<String> chunkConsumer =
                    invocation.getArgument(2);

            Consumer<ProviderStreamMetadata> metadataConsumer =
                    invocation.getArgument(3);

            // Supply provider metadata to the controller.
            metadataConsumer.accept(
                    new ProviderStreamMetadata(
                            "mock-provider-a",
                            false,
                            false,
                            BigDecimal.ZERO
                    )
            );

            // Simulate streaming response chunks.
            chunkConsumer.accept("Hello ");
            chunkConsumer.accept("from Prism!");

            return new ProviderStreamExecutionResult(
                    new ProviderStreamResult(20, 50),
                    "mock-provider-a",
                    false
            );

        }).when(chatCompletionService).stream(
                any(ChatCompletionRequest.class),
                any(GatewayRequestContext.class),
                any(),
                any()
        );

        String requestJson = """
                {
                    "model": "prism-test-model",
                    "stream": true,
                    "messages": [
                        {
                            "role": "user",
                            "content": "Hello"
                        }
                    ]
                }
                """;

        mockMvc.perform(
                        post("/v1/chat/completions")
                                .header("Authorization", "Bearer " + secretKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestJson)
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.TEXT_EVENT_STREAM
                ))
                .andExpect(content().string(containsString("Hello ")))
                .andExpect(content().string(containsString("from Prism!")))
                .andExpect(content().string(
                        containsString("\"finish_reason\":\"stop\"")
                ))
                .andExpect(content().string(containsString("data: [DONE]")));

        verify(chatCompletionService).stream(
                any(ChatCompletionRequest.class),
                any(GatewayRequestContext.class),
                any(),
                any()
        );
    }

    @Test
    void chatCompletion_whenBudgetIsExceeded_shouldReturnTooManyRequests()
            throws Exception {

        String secretKey =
                "prism-sk-budget-test-" + UUID.randomUUID();

        virtualKeyRepository.save(
                createVirtualKey(secretKey, "budget-test-key")
        );

        when(chatCompletionService.complete(
                any(ChatCompletionRequest.class),
                any(GatewayRequestContext.class)))
                .thenThrow(new BudgetExceededException(
                        "Monthly budget exceeded for this virtual key"
                ));

        String requestJson = """
                {
                    "model": "prism-test-model",
                    "messages": [
                        {
                            "role": "user",
                            "content": "Hello"
                        }
                    ]
                }
                """;

        mockMvc.perform(post("/v1/chat/completions")
                        .header("Authorization", "Bearer " + secretKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").value("BUDGET_EXCEEDED"))
                .andExpect(jsonPath("$.message")
                        .value("Monthly budget exceeded for this virtual key"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(header().string("x-prism-provider", "gateway"))
                .andExpect(header().string("x-prism-cache", "miss"))
                .andExpect(header().string("x-prism-fallback", "false"))
                .andExpect(header().string("x-prism-cost-usd", "0.000000"));
    }

    private VirtualKey createVirtualKey(
            String secretKey,
            String name
    ) {

        VirtualKey key = new VirtualKey();

        key.setKeyHash(apiKeyHasher.hash(secretKey));
        key.setName(name);
        key.setAllowedModels(List.of("fast", "smart", "auto", "test-model"));
        key.setMonthlyBudgetUsd(new BigDecimal("100.00"));
        key.setRpmLimit(60);
        key.setTpmLimit(10000L);
        key.setCacheEnabled(true);
        key.setCacheThreshold(new BigDecimal("0.800"));
        key.setActive(true);

        Instant now = Instant.now();

        key.setCreatedAt(now);
        key.setUpdatedAt(now);

        return key;
    }
}
