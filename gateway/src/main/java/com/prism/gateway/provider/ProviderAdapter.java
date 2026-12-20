

package com.prism.gateway.provider;

import java.util.function.Consumer;

public interface ProviderAdapter {

    String getProviderName();

    ProviderResponse complete(ProviderRequest request);

    ProviderStreamResult stream(
            ProviderRequest request,
            Consumer<String> chunkConsumer
    );
}

