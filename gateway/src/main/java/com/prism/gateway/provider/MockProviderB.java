package com.prism.gateway.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

@Component
public class MockProviderB implements ProviderAdapter {

    private final HttpMockProviderClient client;

    public MockProviderB(
            ObjectMapper mapper,
            @Value("${prism.providers.beta.base-url:http://localhost:9002}") String baseUrl,
            @Value("${prism.providers.beta.api-key:mock-key-beta}") String apiKey,
            @Value("${prism.providers.timeout-seconds:30}") long timeoutSeconds
    ) {
        this.client = new HttpMockProviderClient(
                "beta", "beta", baseUrl, apiKey, mapper, timeoutSeconds
        );
    }

    @Override public String getProviderName() { return "mock-provider-b"; }

    @Override public ProviderResponse complete(ProviderRequest request) {
        return client.complete(request);
    }

    @Override public ProviderStreamResult stream(
            ProviderRequest request, Consumer<String> chunkConsumer
    ) {
        return client.stream(request, chunkConsumer);
    }
}
