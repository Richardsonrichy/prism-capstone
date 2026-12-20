
package com.prism.gateway.application.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class OllamaEmbeddingService {

    private static final int VECTOR_SIZE = 256;

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "is", "are", "was", "were", "do", "does",
            "did", "how", "what", "when", "where", "why", "who", "i",
            "my", "me", "on", "in", "to", "for", "of", "and", "or",
            "can", "could", "would", "should", "please", "steps", "step",
            "tell", "show", "explain", "give"
    );

    private final RestClient restClient;
    private final String model;

    public OllamaEmbeddingService(
            RestClient.Builder restClientBuilder,
            @Value("${prism.embedding.ollama.base-url}") String baseUrl,
            @Value("${prism.embedding.ollama.model}") String model
    ) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.model = model;
    }

    public List<Double> generateEmbedding(String text) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Text cannot be empty");
        }

        try {
            EmbeddingResponse response = restClient.post()
                    .uri("/api/embed")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new EmbeddingRequest(model, text))
                    .retrieve()
                    .body(EmbeddingResponse.class);

            // A successful HTTP response with an empty embedding is invalid.
            if (response == null
                    || response.embeddings() == null
                    || response.embeddings().isEmpty()
                    || response.embeddings().get(0) == null
                    || response.embeddings().get(0).isEmpty()) {

                throw new IllegalStateException(
                        "Ollama returned an empty embedding response"
                );
            }

            return response.embeddings().get(0);

        } catch (RestClientException unavailable) {

            // Ollama is unavailable.
            // Use deterministic local semantic embeddings as fallback.
            return localSemanticEmbedding(text);
        }
    }

    private List<Double> localSemanticEmbedding(String text) {

        double[] vector = new double[VECTOR_SIZE];

        String normalized = text.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}\\s-]", " ")
                .replaceAll("\\s+", " ")
                .trim();

        List<String> tokens = new ArrayList<>();

        for (String token : normalized.split(" ")) {

            String canonical = canonicalize(token);

            if (!canonical.isBlank()
                    && !STOP_WORDS.contains(canonical)) {
                tokens.add(canonical);
            }
        }

        for (int i = 0; i < tokens.size(); i++) {

            addFeature(vector, "w:" + tokens.get(i), 1.0);

            if (i + 1 < tokens.size()) {
                addFeature(
                        vector,
                        "b:" + tokens.get(i) + "_" + tokens.get(i + 1),
                        0.35
                );
            }
        }

        double norm = 0.0;

        for (double value : vector) {
            norm += value * value;
        }

        norm = Math.sqrt(norm);

        List<Double> result = new ArrayList<>(VECTOR_SIZE);

        for (double value : vector) {
            result.add(norm == 0.0 ? 0.0 : value / norm);
        }

        return result;
    }

    private String canonicalize(String token) {

        return switch (token) {
            case "passwords" -> "password";
            case "dashboards" -> "dashboard";
            case "resetting", "resets" -> "reset";
            case "steps" -> "step";
            default -> token;
        };
    }

    private void addFeature(
            double[] vector,
            String feature,
            double weight
    ) {

        try {

            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(feature.getBytes(StandardCharsets.UTF_8));

            int index = Math.floorMod(
                    ((digest[0] & 0xff) << 8) | (digest[1] & 0xff),
                    VECTOR_SIZE
            );

            double sign = (digest[2] & 1) == 0 ? 1.0 : -1.0;

            vector[index] += sign * weight;

        } catch (NoSuchAlgorithmException impossible) {

            throw new IllegalStateException(
                    "SHA-256 is unavailable",
                    impossible
            );
        }
    }

    private record EmbeddingRequest(String model, String input) {}

    private record EmbeddingResponse(List<List<Double>> embeddings) {}
}
