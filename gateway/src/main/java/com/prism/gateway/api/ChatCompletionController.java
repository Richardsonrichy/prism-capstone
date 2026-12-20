

package com.prism.gateway.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.prism.gateway.api.dto.ChatCompletionRequest;
import com.prism.gateway.api.dto.ChatCompletionResponse;
import com.prism.gateway.application.context.GatewayRequestContext;
import com.prism.gateway.application.service.ChatCompletionService;
import com.prism.gateway.provider.ProviderStreamMetadata;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

@RestController
public class ChatCompletionController {

    private final ChatCompletionService chatCompletionService;
    private final ObjectMapper objectMapper;

    public ChatCompletionController(
            ChatCompletionService chatCompletionService,
            ObjectMapper objectMapper
    ) {
        this.chatCompletionService = chatCompletionService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/v1/chat/completions")
    public void createChatCompletion(
            @Valid @RequestBody ChatCompletionRequest chatRequest,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) throws IOException {

        GatewayRequestContext context =
                (GatewayRequestContext) httpRequest.getAttribute(
                        "gatewayRequestContext"
                );

        // Non-streaming JSON response.
        if (!chatRequest.isStream()) {

            ChatCompletionResponse response =
                    chatCompletionService.complete(
                            chatRequest,
                            context
                    );

            httpResponse.setStatus(HttpServletResponse.SC_OK);
            httpResponse.setContentType(
                    MediaType.APPLICATION_JSON_VALUE
            );
            httpResponse.setCharacterEncoding("UTF-8");

            // Provider used for this response.
            httpResponse.setHeader(
                    "x-prism-provider",
                    response.getProvider()
            );

            // Whether the response came from semantic cache.
            httpResponse.setHeader(
                    "x-prism-cache",
                    response.isCached() ? "hit" : "miss"
            );

            // Whether provider fallback was used.
            httpResponse.setHeader(
                    "x-prism-fallback",
                    String.valueOf(response.isFallback())
            );

            // Actual provider cost, or zero for cache hits.
            httpResponse.setHeader(
                    "x-prism-cost-usd",
                    response.getCostUsd().toPlainString()
            );

            objectMapper.writeValue(
                    httpResponse.getOutputStream(),
                    response
            );

            return;
        }

        // Streaming SSE response.
        httpResponse.setStatus(HttpServletResponse.SC_OK);
        httpResponse.setContentType("text/event-stream");
        httpResponse.setCharacterEncoding("UTF-8");
        httpResponse.setHeader("Cache-Control", "no-cache");
        httpResponse.setHeader("X-Accel-Buffering", "no");

        long created = Instant.now().getEpochSecond();

        // Holds the latest provider metadata.
        // This is important because the router may switch
        // providers during retry or fallback.
        AtomicReference<ProviderStreamMetadata> streamMetadata =
                new AtomicReference<>();

        try {
            chatCompletionService.stream(
                chatRequest,
                context,

                // Chunk callback: called whenever content arrives.
                chunk -> {

                    try {

                        // Set headers before the first SSE chunk.
                        applyStreamingHeaders(
                                httpResponse,
                                streamMetadata.get()
                        );

                        Map<String, Object> delta =
                                Map.of("content", chunk);

                        Map<String, Object> choice =
                                new LinkedHashMap<>();

                        choice.put("index", 0);
                        choice.put("delta", delta);
                        choice.put("finish_reason", null);

                        Map<String, Object> event =
                                new LinkedHashMap<>();

                        event.put("id", context.getRequestId());
                        event.put(
                                "object",
                                "chat.completion.chunk"
                        );
                        event.put("created", created);
                        event.put("model", chatRequest.getModel());
                        event.put("choices", List.of(choice));

                        writeSseEvent(httpResponse, event);

                    } catch (IOException exception) {

                        throw new RuntimeException(
                                "Failed to write streaming response",
                                exception
                        );
                    }
                },

                // Metadata callback: called when provider
                // information becomes available or changes.
                streamMetadata::set
            );
        } catch (RuntimeException streamFailure) {
            // Before the first chunk, let the global handler return a clean 502.
            // After output has started, preserve the SSE connection contract and
            // send an in-band error rather than attempting to replace the response.
            if (!httpResponse.isCommitted()) {
                throw streamFailure;
            }
            try {
                writeSseEvent(httpResponse, Map.of(
                        "error", Map.of(
                                "type", "upstream_stream_error",
                                "message", streamFailure.getMessage() == null
                                        ? "Upstream stream failed"
                                        : streamFailure.getMessage()
                        )
                ));
                httpResponse.getOutputStream().write(
                        "data: [DONE]\n\n".getBytes(StandardCharsets.UTF_8)
                );
                httpResponse.getOutputStream().flush();
            } catch (IOException ignored) {
                // The client may have disconnected during the stream.
            }
            return;
        }

        // Apply headers even if the provider returned no chunks.
        applyStreamingHeaders(
                httpResponse,
                streamMetadata.get()
        );

        // Final completion chunk.
        Map<String, Object> finalChoice =
                Map.of(
                        "index", 0,
                        "delta", Map.of(),
                        "finish_reason", "stop"
                );

        Map<String, Object> finalEvent =
                Map.of(
                        "id", context.getRequestId(),
                        "object", "chat.completion.chunk",
                        "created", created,
                        "model", chatRequest.getModel(),
                        "choices", List.of(finalChoice)
                );

        writeSseEvent(httpResponse, finalEvent);

        // End the SSE stream.
        httpResponse.getOutputStream().write(
                "data: [DONE]\n\n".getBytes(StandardCharsets.UTF_8)
        );

        httpResponse.getOutputStream().flush();
    }

    /**
     * Applies Prism metadata headers before the response is committed.
     */
    private void applyStreamingHeaders(
            HttpServletResponse response,
            ProviderStreamMetadata metadata
    ) {

        // HTTP headers cannot be changed after the response
        // has been committed to the client.
        if (metadata == null || response.isCommitted()) {
            return;
        }

        response.setHeader(
                "x-prism-provider",
                metadata.providerName()
        );

        response.setHeader(
                "x-prism-cache",
                metadata.cacheHit() ? "hit" : "miss"
        );

        response.setHeader(
                "x-prism-fallback",
                String.valueOf(metadata.fallbackUsed())
        );

        response.setHeader(
                "x-prism-cost-usd",
                metadata.costUsd().toPlainString()
        );
    }

    private void writeSseEvent(
            HttpServletResponse response,
            Map<String, Object> event
    ) throws IOException {

        String json = objectMapper.writeValueAsString(event);

        String sseMessage = "data: " + json + "\n\n";

        response.getOutputStream().write(
                sseMessage.getBytes(StandardCharsets.UTF_8)
        );

        response.getOutputStream().flush();
    }
}
