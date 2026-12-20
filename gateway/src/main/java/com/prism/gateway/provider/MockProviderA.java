package com.prism.gateway.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

@Component
public class MockProviderA implements ProviderAdapter {

    private final HttpMockProviderClient client;

    public MockProviderA(
            ObjectMapper mapper,
            @Value("${prism.providers.alpha.base-url:http://localhost:9001}") String baseUrl,
            @Value("${prism.providers.alpha.api-key:mock-key-alpha}") String apiKey,
            @Value("${prism.providers.timeout-seconds:30}") long timeoutSeconds
    ) {
        this.client = new HttpMockProviderClient(
                "alpha", "alpha", baseUrl, apiKey, mapper, timeoutSeconds
        );
    }

    @Override public String getProviderName() { return "mock-provider-a"; }

    @Override public ProviderResponse complete(ProviderRequest request) {
        return client.complete(request);
    }

    @Override public ProviderStreamResult stream(
            ProviderRequest request, Consumer<String> chunkConsumer
    ) {
        return client.stream(request, chunkConsumer);
    }
}
