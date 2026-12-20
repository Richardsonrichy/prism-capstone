
package com.prism.gateway.provider;

public class ProviderCallException extends RuntimeException {

    private final boolean retryable;

    public ProviderCallException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public ProviderCallException(
            String message,
            boolean retryable,
            Throwable cause
    ) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
