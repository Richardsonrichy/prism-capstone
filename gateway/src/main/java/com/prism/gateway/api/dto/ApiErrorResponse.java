
package com.prism.gateway.api.dto;

import java.time.Instant;

public class ApiErrorResponse {

    private String error;
    private String message;
    private Instant timestamp;

    public ApiErrorResponse(
            String error,
            String message,
            Instant timestamp) {

        this.error = error;
        this.message = message;
        this.timestamp = timestamp;
    }

    public String getError() {
        return error;
    }

    public String getMessage() {
        return message;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}
