
package com.prism.gateway.provider;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConfigurationProperties(prefix = "prism.routing")
public class ProviderFallbackProperties {

    private Map<String, String> fallbacks;

    public Map<String, String> getFallbacks() {
        return fallbacks;
    }

    public void setFallbacks(Map<String, String> fallbacks) {
        this.fallbacks = fallbacks;
    }
}
