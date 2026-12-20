
package com.prism.gateway.provider;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

final class HttpMockProviderClient {

    private final String providerName;
    private final String providerModelPrefix;
    private final String baseUrl;
    private final String apiKey;
    private final RestClient restClient;
    private final ObjectMapper mapper;
    private final HttpClient httpClient;
    private final Duration timeout;

    HttpMockProviderClient(
            String providerName,
            String providerModelPrefix,
            String baseUrl,
            String apiKey,
            ObjectMapper mapper,
            long timeoutSeconds
    ) {
        this.providerName = providerName;
        this.providerModelPrefix = providerModelPrefix;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.mapper = mapper;
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(client);

        requestFactory.setReadTimeout(this.timeout);

        this.restClient = RestClient.builder()
                .baseUrl(this.baseUrl)
                .requestFactory(requestFactory)
                .build();

        this.httpClient = client;
    }

    // Non-streaming completion
    ProviderResponse complete(ProviderRequest request) {

        try {
            String jsonPayload =
                    mapper.writeValueAsString(payload(request, false));

            System.out.println("DEBUG provider URL = " + baseUrl);
            System.out.println("DEBUG provider name = " + providerName);
            System.out.println("DEBUG outgoing JSON = " + jsonPayload);

            // Read provider response as String first.
            String responseBody = restClient.post()
                    .uri("/v1/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(jsonPayload)
                    .retrieve()
                    .body(String.class);

            if (responseBody == null || responseBody.isBlank()) {
                throw new ProviderCallException(
                        providerName + " returned an empty response",
                        true
                );
            }

            // Explicitly parse JSON using ObjectMapper.
            JsonNode body = mapper.readTree(responseBody);

            if (body == null) {
                throw new ProviderCallException(
                        providerName + " returned an invalid response",
                        false
                );
            }

            String content = body.path("choices")
                    .path(0)
                    .path("message")
                    .path("content")
                    .asText(null);

            JsonNode usage = body.path("usage");

            if (content == null || usage.isMissingNode()
                    || usage.isNull()) {
                throw new ProviderCallException(
                        providerName + " returned malformed completion JSON",
                        false
                );
            }

            long promptTokens = usage.path("prompt_tokens").asLong();
            long completionTokens =
                    usage.path("completion_tokens").asLong();

            return new ProviderResponse(
                    content,
                    promptTokens,
                    completionTokens
            );

        } catch (ProviderCallException ex) {
            throw ex;

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            throw new ProviderCallException(
                    providerName + " HTTP " + status + ": "
                            + ex.getResponseBodyAsString(),
                    status == 429 || status >= 500
            );

        } catch (ResourceAccessException ex) {
            throw new ProviderCallException(
                    providerName + " timed out or is unreachable",
                    true,
                    ex
            );

        } catch (JsonProcessingException ex) {
            throw new ProviderCallException(
                    providerName + " failed to process JSON response",
                    false,
                    ex
            );
        }
    }

    // Streaming completion
    ProviderStreamResult stream(
            ProviderRequest request,
            Consumer<String> chunkConsumer
    ) {

        try {
            byte[] body = mapper.writeValueAsBytes(
                    payload(request, true)
            );

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(
                            baseUrl + "/v1/chat/completions"
                    ))
                    .timeout(timeout)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();

            HttpResponse<InputStream> response = httpClient.send(
                    httpRequest,
                    HttpResponse.BodyHandlers.ofInputStream()
            );

            int status = response.statusCode();

            if (status < 200 || status >= 300) {

                String error;

                try (InputStream input = response.body()) {
                    error = new String(
                            input.readAllBytes(),
                            StandardCharsets.UTF_8
                    );
                }

                throw new ProviderCallException(
                        providerName + " HTTP " + status + ": " + error,
                        status == 429 || status >= 500
                );
            }

            long promptTokens = 0;
            long completionTokens = 0;

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            response.body(),
                            StandardCharsets.UTF_8
                    ))) {

                String line;

                while ((line = reader.readLine()) != null) {

                    if (!line.startsWith("data: ")) {
                        continue;
                    }

                    String data = line.substring(6).trim();

                    if ("[DONE]".equals(data)) {
                        break;
                    }

                    JsonNode event = mapper.readTree(data);

                    JsonNode delta = event.path("choices")
                            .path(0)
                            .path("delta");

                    String content = delta.path("content").asText("");

                    if (!content.isEmpty()) {
                        chunkConsumer.accept(content);
                    }

                    JsonNode usage = event.path("usage");

                    if (!usage.isMissingNode() && !usage.isNull()) {
                        promptTokens = usage.path("prompt_tokens")
                                .asLong(promptTokens);

                        completionTokens =
                                usage.path("completion_tokens")
                                        .asLong(completionTokens);
                    }
                }
            }

            return new ProviderStreamResult(
                    promptTokens,
                    completionTokens
            );

        } catch (ProviderCallException ex) {
            throw ex;

        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();

            throw new ProviderCallException(
                    providerName + " streaming call interrupted",
                    false,
                    ex
            );

        } catch (Exception ex) {
            throw new ProviderCallException(
                    providerName + " streaming response failed",
                    true,
                    ex
            );
        }
    }

    // Build provider-specific request payload
    private Map<String, Object> payload(
            ProviderRequest request,
            boolean stream
    ) {

        String suffix = request.model().endsWith("-large")
                ? "-large"
                : "-small";

        Map<String, Object> body = new LinkedHashMap<>();

        body.put(
                "model",
                providerModelPrefix + suffix
        );

        body.put(
                "messages",
                request.messages().stream()
                        .map(message -> Map.of(
                                "role", message.role(),
                                "content", message.content()
                        ))
                        .toList()
        );

        body.put("stream", stream);

        if (stream) {
            body.put(
                    "stream_options",
                    Map.of("include_usage", true)
            );
        }

        return body;
    }
}



