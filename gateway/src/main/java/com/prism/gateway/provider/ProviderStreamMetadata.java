
package com.prism.gateway.provider;

import java.math.BigDecimal;

public record ProviderStreamMetadata(
        String providerName,
        boolean cacheHit,
        boolean fallbackUsed,
        BigDecimal costUsd
) {}
