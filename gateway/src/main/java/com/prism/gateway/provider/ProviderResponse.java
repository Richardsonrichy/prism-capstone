
package com.prism.gateway.provider;

public record ProviderResponse(
        String content,
        long inputTokens,
        long outputTokens
) {
}
