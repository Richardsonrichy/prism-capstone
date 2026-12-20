
package com.prism.gateway.provider;

public record ProviderExecutionResult(
        ProviderResponse response,
        String providerName,
        boolean fallbackUsed
) {
}
