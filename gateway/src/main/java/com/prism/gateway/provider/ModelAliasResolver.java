package com.prism.gateway.provider;

import org.springframework.stereotype.Service;

@Service
public class ModelAliasResolver {

    private final ModelAliasProperties aliasProperties;

    public ModelAliasResolver(ModelAliasProperties aliasProperties) {
        this.aliasProperties = aliasProperties;
    }

    public String resolve(String model) {

        String actualModel = aliasProperties.getAliases().get(model);

        if (actualModel == null) {
            return model;
        }

        return actualModel;
    }
}