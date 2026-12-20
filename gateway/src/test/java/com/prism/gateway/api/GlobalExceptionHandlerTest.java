
package com.prism.gateway.api;

import com.prism.gateway.api.dto.ApiErrorResponse;
import com.prism.gateway.application.exception.BudgetExceededException;
import com.prism.gateway.application.exception.TokenRateLimitExceededException;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler();

    @Test
    void handleBudgetExceeded_shouldReturnBudgetExceededErrorAndHeaders() {

        BudgetExceededException exception =
                new BudgetExceededException(
                        "Monthly budget exceeded for this virtual key"
                );

        ResponseEntity<ApiErrorResponse> response =
                handler.handleBudgetExceeded(exception);

        assertNotNull(response);

        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                response.getStatusCode()
        );

        assertEquals(
                "BUDGET_EXCEEDED",
                response.getBody().getError()
        );

        assertEquals(
                "Monthly budget exceeded for this virtual key",
                response.getBody().getMessage()
        );

        assertNotNull(response.getBody().getTimestamp());

        assertPrismHeaders(response);
    }

    @Test
    void handleTokenRateLimitExceeded_shouldReturnTpmErrorAndHeaders() {

        TokenRateLimitExceededException exception =
                new TokenRateLimitExceededException(
                        "Token per minute limit exceeded for this virtual key"
                );

        ResponseEntity<ApiErrorResponse> response =
                handler.handleTokenRateLimitExceeded(exception);

        assertNotNull(response);

        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                response.getStatusCode()
        );

        assertEquals(
                "TPM_LIMIT_EXCEEDED",
                response.getBody().getError()
        );

        assertEquals(
                "Token per minute limit exceeded for this virtual key",
                response.getBody().getMessage()
        );

        assertNotNull(response.getBody().getTimestamp());

        assertPrismHeaders(response);
    }

    private void assertPrismHeaders(
            ResponseEntity<ApiErrorResponse> response) {

        assertEquals(
                "gateway",
                response.getHeaders().getFirst("x-prism-provider")
        );

        assertEquals(
                "miss",
                response.getHeaders().getFirst("x-prism-cache")
        );

        assertEquals(
                "false",
                response.getHeaders().getFirst("x-prism-fallback")
        );

        assertEquals(
                "0.000000",
                response.getHeaders().getFirst("x-prism-cost-usd")
        );
    }
}
