
package com.prism.gateway.application.exception;

public class TokenRateLimitExceededException extends RuntimeException {

    public TokenRateLimitExceededException(String message) {
        super(message);
    }
}
