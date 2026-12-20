
package com.prism.gateway.provider;

public record ProviderStreamExecutionResult(
        ProviderStreamResult usage,
        String providerName,
        boolean fallbackUsed
) {
}
