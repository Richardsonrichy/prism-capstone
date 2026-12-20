package com.prism.gateway.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Loads the supplied gateway configuration and translates its provider
 * registry, aliases and ordered fallback definitions into the gateway's
 * runtime routing property objects.
 */
@Component
@Order(1)
public class GatewayConfigLoader implements CommandLineRunner {

    private final ObjectMapper mapper;
    private final ModelAliasProperties aliases;
    private final ModelRoutingProperties routing;
    private final ProviderFallbackProperties fallbacks;

    public GatewayConfigLoader(
            ObjectMapper mapper,
            ModelAliasProperties aliases,
            ModelRoutingProperties routing,
            ProviderFallbackProperties fallbacks
    ) {
        this.mapper = mapper;
        this.aliases = aliases;
        this.routing = routing;
        this.fallbacks = fallbacks;
    }

    @Override
    public void run(String... args) {
        try {
            JsonNode root = mapper.readTree(
                    new ClassPathResource("data/gateway_config.sample.json").getInputStream()
            );

            Map<String, String> providerAdapters = new LinkedHashMap<>();
            JsonNode providers = root.path("providers");
            if (!providers.isArray() || providers.size() == 0) {
                throw new IllegalStateException("gateway_config.sample.json has no providers");
            }

            for (JsonNode provider : providers) {
                String name = provider.path("name").asText();
                String adapter = switch (name.toLowerCase()) {
                    case "alpha" -> "mock-provider-a";
                    case "beta" -> "mock-provider-b";
                    default -> throw new IllegalStateException(
                            "No provider adapter registered for: " + name
                    );
                };
                providerAdapters.put(name, adapter);
            }

            Map<String, String> aliasMap = new LinkedHashMap<>();
            Map<String, String> modelMap = new LinkedHashMap<>();
            Map<String, String> fallbackMap = new LinkedHashMap<>();

            JsonNode modelAliases = root.path("model_aliases");
            for (String tier : new String[]{"fast", "smart"}) {
                JsonNode alias = modelAliases.path(tier);
                String primaryModel = alias.path("primary").asText();
                if (primaryModel.isBlank()) {
                    throw new IllegalStateException("Missing primary model for alias " + tier);
                }

                String primaryProvider = primaryModel.startsWith("beta-") ? "beta" : "alpha";
                modelMap.put(primaryModel, providerAdapters.get(primaryProvider));
                aliasMap.put(tier, primaryModel);

                JsonNode fallbackList = alias.path("fallbacks");
                if (fallbackList.isArray()) {
                    for (JsonNode fallback : fallbackList) {
                        String fallbackModel = fallback.asText();
                        String fallbackProvider = fallbackModel.startsWith("beta-")
                                ? "beta" : "alpha";
                        modelMap.put(fallbackModel, providerAdapters.get(fallbackProvider));
                        // ProviderRouter accepts one ordered fallback at present.
                        if (!fallbackMap.containsKey(primaryModel)) {
                            fallbackMap.put(primaryModel, providerAdapters.get(fallbackProvider));
                        }
                    }
                }
            }

            if (!aliasMap.containsKey("fast") || !aliasMap.containsKey("smart")) {
                throw new IllegalStateException("Both fast and smart aliases are required");
            }

            aliases.setAliases(aliasMap);
            routing.setModels(modelMap);
            fallbacks.setFallbacks(fallbackMap);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to load data/gateway_config.sample.json", exception
            );
        }
    }
}
