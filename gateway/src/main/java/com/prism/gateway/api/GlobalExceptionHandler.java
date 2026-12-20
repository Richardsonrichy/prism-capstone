
package com.prism.gateway.api;

import com.prism.gateway.api.dto.ApiErrorResponse;
import com.prism.gateway.application.exception.AuthenticationException;
import com.prism.gateway.application.exception.BudgetExceededException;
import com.prism.gateway.application.exception.ModelNotAllowedException;
import com.prism.gateway.application.exception.TokenRateLimitExceededException;
import com.prism.gateway.application.context.GatewayRequestContext;
import com.prism.gateway.application.service.UsageService;
import com.prism.gateway.provider.ProviderCallException;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @Autowired(required = false)
    private UsageService usageService;

    private void recordRejected(
            HttpServletRequest request,
            String status,
            String model) {

        if (usageService == null) {
            return;
        }

        Object value = request.getAttribute("gatewayRequestContext");

        if (!(value instanceof GatewayRequestContext context)) {
            return;
        }

        usageService.recordUsage(
                context.getVirtualKey(),
                context.getRequestId(),
                model,
                0,
                0,
                BigDecimal.ZERO,
                "gateway",
                false,
                false,
                status,
                0L,
                context.getRequestedModel(),
                context.getRoutingTier(),
                context.getRoutingReason()
        );
    }

    private ResponseEntity<ApiErrorResponse> prismErrorResponse(
            HttpStatus status,
            String error,
            String message) {

        ApiErrorResponse response = new ApiErrorResponse(
                error,
                message,
                Instant.now()
        );

        return ResponseEntity.status(status)
                .header("x-prism-provider", "gateway")
                .header("x-prism-cache", "miss")
                .header("x-prism-fallback", "false")
                .header("x-prism-cost-usd", "0.000000")
                .body(response);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthenticationException(
            AuthenticationException exception) {

        return prismErrorResponse(
                HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED",
                exception.getMessage()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidationException(
            MethodArgumentNotValidException exception) {

        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error ->
                        error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));

        return prismErrorResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                message
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleMalformedJson(
            HttpMessageNotReadableException exception) {

        return prismErrorResponse(
                HttpStatus.BAD_REQUEST,
                "INVALID_REQUEST_BODY",
                "Request body is missing or contains invalid JSON"
        );
    }

    @ExceptionHandler(BudgetExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleBudgetExceeded(
            BudgetExceededException exception) {

        return prismErrorResponse(
                HttpStatus.TOO_MANY_REQUESTS,
                "BUDGET_EXCEEDED",
                exception.getMessage()
        );
    }

    @ExceptionHandler(TokenRateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleTokenRateLimitExceeded(
            TokenRateLimitExceededException exception) {

        return prismErrorResponse(
                HttpStatus.TOO_MANY_REQUESTS,
                "TPM_LIMIT_EXCEEDED",
                exception.getMessage()
        );
    }

    @ExceptionHandler(ModelNotAllowedException.class)
    public ResponseEntity<ApiErrorResponse> handleModelNotAllowed(
            ModelNotAllowedException exception,
            HttpServletRequest request) {

        recordRejected(request, "MODEL_NOT_ALLOWED", null);

        return prismErrorResponse(
                HttpStatus.FORBIDDEN,
                "MODEL_NOT_ALLOWED",
                exception.getMessage()
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidModelOrConfiguration(
            IllegalArgumentException exception,
            HttpServletRequest request) {

        recordRejected(request, "INVALID_MODEL", null);

        return prismErrorResponse(
                HttpStatus.BAD_REQUEST,
                "INVALID_MODEL",
                exception.getMessage()
        );
    }

    @ExceptionHandler(ProviderCallException.class)
    public ResponseEntity<ApiErrorResponse> handleProviderFailure(
            ProviderCallException exception) {

        return prismErrorResponse(
                HttpStatus.BAD_GATEWAY,
                "UPSTREAM_PROVIDER_ERROR",
                exception.getMessage()
        );
    }
}
