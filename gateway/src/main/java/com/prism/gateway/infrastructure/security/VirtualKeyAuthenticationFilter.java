

package com.prism.gateway.infrastructure.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.prism.gateway.api.dto.ApiErrorResponse;
import com.prism.gateway.application.context.GatewayRequestContext;
import com.prism.gateway.application.exception.AuthenticationException;
import com.prism.gateway.application.service.AuthenticationService;
import com.prism.gateway.application.service.RateLimitService;
import com.prism.gateway.application.service.UsageService;
import com.prism.gateway.domain.entity.VirtualKey;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Component
public class VirtualKeyAuthenticationFilter extends OncePerRequestFilter {

    private final AuthenticationService authenticationService;
    private final ObjectMapper objectMapper;
    private final RateLimitService rateLimitService;

    @Autowired(required = false)
    private UsageService usageService;

    public VirtualKeyAuthenticationFilter(
            AuthenticationService authenticationService,
            ObjectMapper objectMapper,
            RateLimitService rateLimitService) {

        this.authenticationService = authenticationService;
        this.objectMapper = objectMapper;
        this.rateLimitService = rateLimitService;
    }

    @Override
protected boolean shouldNotFilter(HttpServletRequest request) {

    String requestURI = request.getRequestURI();
    String method = request.getMethod();

    return "OPTIONS".equalsIgnoreCase(method)
            || requestURI.startsWith("/admin/")
            || requestURI.equals("/virtual-keys")
            || requestURI.equals("/actuator/health")
            || requestURI.equals("/actuator/health/");
}

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authorization = request.getHeader("Authorization");

        if (authorization == null || !authorization.startsWith("Bearer ")) {
            sendUnauthorizedResponse(
                    response,
                    "Missing or invalid Authorization header"
            );
            return;
        }

        String apiKey = authorization.substring(7);

        try {

            VirtualKey virtualKey =
                    authenticationService.authenticate(apiKey);

            String requestId = UUID.randomUUID().toString();

            GatewayRequestContext context =
                    new GatewayRequestContext(virtualKey, requestId);

            request.setAttribute("gatewayRequestContext", context);

            boolean isChatCompletion =
                    "POST".equalsIgnoreCase(request.getMethod())
                    && "/v1/chat/completions".equals(request.getRequestURI());

            if (!isChatCompletion) {
                filterChain.doFilter(request, response);
                return;
            }

            CachedBodyHttpServletRequest wrappedRequest =
                    new CachedBodyHttpServletRequest(request);

            String requestedModel =
                    extractRequestedModel(wrappedRequest);

            if (!rateLimitService.allowRequest(
                    virtualKey.getId().toString(),
                    virtualKey.getRpmLimit())) {

                if (usageService != null) {
                    usageService.recordUsage(
                            virtualKey,
                            requestId,
                            requestedModel,
                            0,
                            0,
                            BigDecimal.ZERO,
                            "gateway",
                            false,
                            false,
                            "RATE_LIMITED",
                            0L
                    );
                }

                sendRateLimitResponse(response);
                return;
            }

            filterChain.doFilter(wrappedRequest, response);

        } catch (AuthenticationException exception) {

            sendUnauthorizedResponse(
                    response,
                    exception.getMessage()
            );
        }
    }

    private String extractRequestedModel(
            CachedBodyHttpServletRequest request) {

        try {
            JsonNode jsonNode =
                    objectMapper.readTree(request.getCachedBody());

            if (jsonNode != null
                    && jsonNode.hasNonNull("model")) {

                String model = jsonNode.get("model").asText();

                if (!model.isBlank()) {
                    return model;
                }
            }

        } catch (IOException | RuntimeException exception) {
            // Preserve request logging even when the body is invalid.
        }

        return "unknown";
    }

    private void setPrismHeaders(HttpServletResponse response) {

        response.setHeader("x-prism-provider", "gateway");
        response.setHeader("x-prism-cache", "miss");
        response.setHeader("x-prism-fallback", "false");
        response.setHeader("x-prism-cost-usd", "0.000000");
    }

    private void sendRateLimitResponse(
            HttpServletResponse response) throws IOException {

        response.setStatus(429);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        setPrismHeaders(response);

        ApiErrorResponse errorResponse =
                new ApiErrorResponse(
                        "RATE_LIMIT_EXCEEDED",
                        "Requests per minute limit exceeded",
                        Instant.now()
                );

        objectMapper.writeValue(
                response.getWriter(),
                errorResponse
        );
    }

    private void sendUnauthorizedResponse(
            HttpServletResponse response,
            String message) throws IOException {

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        setPrismHeaders(response);

        ApiErrorResponse errorResponse =
                new ApiErrorResponse(
                        "UNAUTHORIZED",
                        message,
                        Instant.now()
                );

        objectMapper.writeValue(
                response.getWriter(),
                errorResponse
        );
    }
}
