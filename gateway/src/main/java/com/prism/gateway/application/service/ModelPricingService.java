package com.prism.gateway.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

@Service
public class ModelPricingService {

    private static final BigDecimal TOKENS_PER_MILLION =
            new BigDecimal("1000000");

    private final ObjectMapper objectMapper;
    private final String modelA;
    private final String modelB;
    private final Map<String, ModelPricing> pricingByModel = new HashMap<>();

    public ModelPricingService(
            ObjectMapper objectMapper,
            @Value("${prism.pricing.model-a:alpha-small}") String modelA,
            @Value("${prism.pricing.model-b:alpha-large}") String modelB
    ) {
        this.objectMapper = objectMapper;
        this.modelA = modelA;
        this.modelB = modelB;
    }

    @PostConstruct
    void loadPricing() {
        try {
            JsonNode root = objectMapper.readTree(
                    new ClassPathResource("data/model_pricing.json").getInputStream()
            );

            Iterator<Map.Entry<String, JsonNode>> entries = root.fields();
            while (entries.hasNext()) {
                Map.Entry<String, JsonNode> entry = entries.next();
                JsonNode value = entry.getValue();

                if (value.has("input_per_1m") && value.has("output_per_1m")) {
                    pricingByModel.put(entry.getKey(), new ModelPricing(
                            value.get("input_per_1m").decimalValue(),
                            value.get("output_per_1m").decimalValue()
                    ));
                }
            }

            // Preserve the gateway's existing public aliases while sourcing
            // their prices from the official Airtribe model-pricing dataset.
            pricingByModel.put("prism-model-a", requiredPrice(modelA));
            pricingByModel.put("prism-model-b", requiredPrice(modelB));

            if (pricingByModel.isEmpty()) {
                throw new IllegalStateException("No model prices were loaded");
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to load data/model_pricing.json", exception
            );
        }
    }

    private ModelPricing requiredPrice(String model) {
        ModelPricing price = pricingByModel.get(model);
        if (price == null) {
            throw new IllegalStateException(
                    "Model alias points to a model without pricing: " + model
            );
        }
        return price;
    }

    public ModelPricing getPricing(String model) {
        ModelPricing pricing = pricingByModel.get(model);
        if (pricing == null) {
            throw new IllegalArgumentException(
                    "Pricing not configured for model: " + model
            );
        }
        return pricing;
    }

    public BigDecimal calculateCost(
            String model,
            long inputTokens,
            long outputTokens
    ) {
        return calculateCost(model, null, inputTokens, outputTokens);
    }

    public BigDecimal calculateCost(
            String model,
            String providerName,
            long inputTokens,
            long outputTokens
    ) {
        if (inputTokens < 0 || outputTokens < 0) {
            throw new IllegalArgumentException("Token counts cannot be negative");
        }

        String priceModel = model;
        if (providerName != null && providerName.equalsIgnoreCase("mock-provider-b")) {
            if (model.endsWith("-small")) priceModel = "beta-small";
            else if (model.endsWith("-large")) priceModel = "beta-large";
        }
        ModelPricing pricing = getPricing(priceModel);
        BigDecimal inputCost = BigDecimal.valueOf(inputTokens)
                .multiply(pricing.inputPricePerMillionTokens())
                .divide(TOKENS_PER_MILLION);
        BigDecimal outputCost = BigDecimal.valueOf(outputTokens)
                .multiply(pricing.outputPricePerMillionTokens())
                .divide(TOKENS_PER_MILLION);

        return inputCost.add(outputCost);
    }

    public record ModelPricing(
            BigDecimal inputPricePerMillionTokens,
            BigDecimal outputPricePerMillionTokens
    ) {}
}
