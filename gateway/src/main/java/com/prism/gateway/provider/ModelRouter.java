package com.prism.gateway.provider;

import org.springframework.stereotype.Service;

@Service
public class ModelRouter {

    private final ModelRoutingProperties routingProperties;

    public ModelRouter(ModelRoutingProperties routingProperties) {
        this.routingProperties = routingProperties;
    }

    public String getProviderName(String model) {

        String providerName = routingProperties.getModels().get(model);

        if (providerName == null) {
            throw new IllegalArgumentException(
                    "No provider configured for model: " + model
            );
        }

        return providerName;
    }
}
