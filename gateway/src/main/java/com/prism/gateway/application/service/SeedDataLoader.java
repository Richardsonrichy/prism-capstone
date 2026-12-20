package com.prism.gateway.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.VirtualKeyRepository;
import com.prism.gateway.infrastructure.security.ApiKeyHasher;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
public class SeedDataLoader implements CommandLineRunner {

    private final ObjectMapper objectMapper;
    private final VirtualKeyRepository virtualKeyRepository;
    private final ApiKeyHasher apiKeyHasher;

    public SeedDataLoader(
            ObjectMapper objectMapper,
            VirtualKeyRepository virtualKeyRepository,
            ApiKeyHasher apiKeyHasher
    ) {
        this.objectMapper = objectMapper;
        this.virtualKeyRepository = virtualKeyRepository;
        this.apiKeyHasher = apiKeyHasher;
    }

    @Override
    @Transactional
    public void run(String... args) {
        try {
            JsonNode root = objectMapper.readTree(
                    new ClassPathResource("data/seed_keys.json").getInputStream()
            );

            for (JsonNode tenant : root.path("tenants")) {
                String rawKey = requiredText(tenant, "virtual_key");
                String keyHash = apiKeyHasher.hash(rawKey);

                // Idempotent: do not overwrite an existing key or its usage.
                if (virtualKeyRepository.findByKeyHash(keyHash).isPresent()) {
                    continue;
                }

                JsonNode limits = tenant.path("rate_limit");
                JsonNode cache = tenant.path("semantic_cache");

                List<String> allowedModels = new ArrayList<>();
                tenant.path("model_allowlist").forEach(
                        model -> allowedModels.add(model.asText())
                );

                VirtualKey key = new VirtualKey();
                key.setKeyHash(keyHash);
                key.setName(requiredText(tenant, "team"));
                key.setAllowedModels(allowedModels);
                key.setMonthlyBudgetUsd(
                        tenant.path("monthly_budget_usd").decimalValue()
                );
                key.setRpmLimit(limits.path("requests_per_minute").asInt());
                key.setTpmLimit(limits.path("tokens_per_minute").asLong());
                key.setCacheEnabled(cache.path("enabled").asBoolean(false));
                key.setCacheThreshold(
                        cache.has("similarity_threshold")
                                ? cache.path("similarity_threshold").decimalValue()
                                : new BigDecimal("0.920")
                );
                key.setActive(true);

                Instant now = Instant.now();
                key.setCreatedAt(now);
                key.setUpdatedAt(now);
                virtualKeyRepository.save(key);
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to load data/seed_keys.json", exception
            );
        }
    }

    private String requiredText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.asText().isBlank()) {
            throw new IllegalStateException(
                    "Missing required field in seed_keys.json: " + field
            );
        }
        return value.asText();
    }
}
