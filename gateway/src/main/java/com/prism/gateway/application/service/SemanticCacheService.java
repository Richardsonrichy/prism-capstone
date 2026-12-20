

package com.prism.gateway.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.prism.gateway.domain.entity.SemanticCacheEntry;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.SemanticCacheRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
public class SemanticCacheService {

    private final SemanticCacheRepository cacheRepository;
    private final OllamaEmbeddingService embeddingService;
    private final CosineSimilarityService similarityService;
    private final ObjectMapper objectMapper;
    private final long ttlHours;

    public SemanticCacheService(
            SemanticCacheRepository cacheRepository,
            OllamaEmbeddingService embeddingService,
            CosineSimilarityService similarityService,
            ObjectMapper objectMapper,
            @Value("${prism.cache.ttl-hours:24}") long ttlHours
    ) {
        this.cacheRepository = cacheRepository;
        this.embeddingService = embeddingService;
        this.similarityService = similarityService;
        this.objectMapper = objectMapper;
        this.ttlHours = ttlHours;
    }

    /**
     * Holds both the cache result and the embedding generated
     * during the lookup. The same embedding can be reused when
     * saving a cache miss.
     */
    public record CacheLookup(
            Optional<String> response,
            List<Double> embedding
    ) {
    }

    /**
     * Searches for a semantically similar cached response.
     * Generates the prompt embedding only once.
     */
    public CacheLookup lookup(
            VirtualKey virtualKey,
            String model,
            String prompt
    ) {

        if (!isCacheEnabled(virtualKey)
                || prompt == null
                || prompt.isBlank()
                || isTimeSensitive(prompt)) {

            return new CacheLookup(
                    Optional.empty(),
                    null
            );
        }

        // Generate embedding once.
        List<Double> promptEmbedding =
                embeddingService.generateEmbedding(prompt);

        String promptHash = generateHash(prompt);
        Instant now = Instant.now();

        // First, check for an exact prompt match.
        Optional<SemanticCacheEntry> exactMatch =
                cacheRepository
                        .findFirstByVirtualKeyIdAndModelAndPromptHashAndExpiresAtAfter(
                                virtualKey.getId(),
                                model,
                                promptHash,
                                now
                        );

        if (exactMatch.isPresent()) {

            String response = updateCacheHit(
                    exactMatch.get(),
                    now
            );

            return new CacheLookup(
                    Optional.of(response),
                    promptEmbedding
            );
        }

        // No exact match: compare semantic similarity.
        List<SemanticCacheEntry> entries =
                cacheRepository.findByVirtualKeyIdAndModelAndExpiresAtAfter(
                        virtualKey.getId(),
                        model,
                        now
                );

        double threshold = getSimilarityThreshold(virtualKey);

        SemanticCacheEntry bestMatch = null;
        double highestSimilarity = -1.0;

        for (SemanticCacheEntry entry : entries) {

            List<Double> storedEmbedding =
                    deserializeEmbedding(entry.getEmbeddingJson());

            double similarity =
                    similarityService.calculateSimilarity(
                            promptEmbedding,
                            storedEmbedding
                    );

            if (similarity > highestSimilarity) {
                highestSimilarity = similarity;
                bestMatch = entry;
            }
        }

        if (bestMatch != null && highestSimilarity >= threshold) {

            String response = updateCacheHit(
                    bestMatch,
                    now
            );

            return new CacheLookup(
                    Optional.of(response),
                    promptEmbedding
            );
        }

        // Cache miss: return the embedding for later reuse.
        return new CacheLookup(
                Optional.empty(),
                promptEmbedding
        );
    }

    /**
     * Backward-compatible lookup method.
     */
    public Optional<String> findCachedResponse(
            VirtualKey virtualKey,
            String model,
            String prompt
    ) {
        return lookup(virtualKey, model, prompt).response();
    }

    /**
     * Saves a successful provider response using an embedding
     * that was already generated during cache lookup.
     */
    public void saveResponse(
            VirtualKey virtualKey,
            String model,
            String prompt,
            List<Double> embedding,
            String response
    ) {

        if (!isCacheEnabled(virtualKey)
                || prompt == null
                || prompt.isBlank()
                || isTimeSensitive(prompt)
                || embedding == null
                || embedding.isEmpty()
                || response == null
                || response.isBlank()) {
            return;
        }

        Instant now = Instant.now();

        SemanticCacheEntry entry = new SemanticCacheEntry();

        entry.setVirtualKeyId(virtualKey.getId());
        entry.setPromptText(prompt);
        entry.setPromptHash(generateHash(prompt));
        entry.setEmbeddingJson(serializeEmbedding(embedding));
        entry.setResponseText(response);
        entry.setModel(model);
        entry.setHitCount(0L);
        entry.setExpiresAt(now.plus(ttlHours, ChronoUnit.HOURS));
        entry.setLastAccessedAt(now);

        cacheRepository.save(entry);
    }

    private boolean isTimeSensitive(String prompt) {
        String normalized = prompt.toLowerCase(java.util.Locale.ROOT);
        return java.util.List.of(
                "current status", "right now", "currently",
                "latest", "today", "this week", "live status",
                "real-time", "real time", "stock price", "weather"
        ).stream().anyMatch(normalized::contains);
    }

    private boolean isCacheEnabled(VirtualKey virtualKey) {

        return virtualKey != null
                && Boolean.TRUE.equals(virtualKey.getCacheEnabled());
    }

    private double getSimilarityThreshold(VirtualKey virtualKey) {

        if (virtualKey.getCacheThreshold() == null) {
            return 0.90;
        }

        double threshold =
                virtualKey.getCacheThreshold().doubleValue();

        if (threshold < 0.0 || threshold > 1.0) {
            throw new IllegalStateException(
                    "Cache similarity threshold must be between 0 and 1"
            );
        }

        return threshold;
    }

    private String updateCacheHit(
            SemanticCacheEntry entry,
            Instant now
    ) {

        long currentHits = entry.getHitCount() == null
                ? 0L
                : entry.getHitCount();

        entry.setHitCount(currentHits + 1);
        entry.setLastAccessedAt(now);

        cacheRepository.save(entry);

        return entry.getResponseText();
    }

    private String serializeEmbedding(List<Double> embedding) {

        try {
            return objectMapper.writeValueAsString(embedding);

        } catch (JsonProcessingException exception) {

            throw new IllegalStateException(
                    "Could not serialize embedding",
                    exception
            );
        }
    }

    private List<Double> deserializeEmbedding(String embeddingJson) {

        try {
            return objectMapper.readValue(
                    embeddingJson,
                    new TypeReference<List<Double>>() {}
            );

        } catch (JsonProcessingException exception) {

            throw new IllegalStateException(
                    "Could not deserialize stored embedding",
                    exception
            );
        }
    }

    private String generateHash(String prompt) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    prompt.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable",
                    exception
            );
        }
    }
}

