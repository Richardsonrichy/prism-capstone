
package com.prism.gateway.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.prism.gateway.application.service.AuthenticationService;
import com.prism.gateway.application.service.RateLimitService;
import com.prism.gateway.domain.entity.VirtualKey;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VirtualKeyAuthenticationFilterTest {

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    private ObjectMapper objectMapper;
    private RateLimitService rateLimitService;
    private VirtualKeyAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        rateLimitService = new RateLimitService();

        filter = new VirtualKeyAuthenticationFilter(
                authenticationService,
                objectMapper,
                rateLimitService
        );
    }

    @Test
    void shouldReturn429WhenRateLimitIsExceeded() throws Exception {

        // Arrange
        VirtualKey virtualKey = new VirtualKey();
        virtualKey.setId(3L);
        virtualKey.setActive(true);
        virtualKey.setRpmLimit(1);

        when(authenticationService.authenticate("sample-api-key"))
                .thenReturn(virtualKey);

        when(request.getRequestURI())
                .thenReturn("/v1/chat/completions");

        when(request.getMethod())
                .thenReturn("POST");

        when(request.getHeader("Authorization"))
                .thenReturn("Bearer sample-api-key");

        StringWriter responseBody = new StringWriter();

        when(response.getWriter())
                .thenReturn(new PrintWriter(responseBody));

        // First request should pass.
        filter.doFilter(request, response, filterChain);

        // Create a fresh request for the second invocation.
        HttpServletRequest secondRequest =
                mock(HttpServletRequest.class);

        when(secondRequest.getRequestURI())
                .thenReturn("/v1/chat/completions");

        when(secondRequest.getMethod())
                .thenReturn("POST");

        when(secondRequest.getHeader("Authorization"))
                .thenReturn("Bearer sample-api-key");

        // Reset response mock for the second request.
        reset(response);

        when(response.getWriter())
                .thenReturn(new PrintWriter(responseBody));

        // Second request should exceed the RPM limit.
        filter.doFilter(secondRequest, response, filterChain);

        // Assert HTTP 429.
        verify(response).setStatus(429);
        verify(response).setContentType("application/json");
        verify(response).setCharacterEncoding("UTF-8");

        // Verify Prism response headers.
        verify(response).setHeader("x-prism-provider", "gateway");
        verify(response).setHeader("x-prism-cache", "miss");
        verify(response).setHeader("x-prism-fallback", "false");
        verify(response).setHeader("x-prism-cost-usd", "0.000000");

        // Filter chain should execute only for the first request.
        verify(filterChain, times(1))
                .doFilter(any(HttpServletRequest.class), eq(response));

        assertTrue(
                responseBody.toString().contains("RATE_LIMIT_EXCEEDED"),
                "Response should contain RATE_LIMIT_EXCEEDED"
        );
    }
}
