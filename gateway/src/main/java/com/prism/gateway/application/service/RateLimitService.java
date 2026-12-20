
package com.prism.gateway.application.service;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitService {

    private static final long WINDOW_SECONDS = 60;

    private final ConcurrentHashMap<String, RateLimitWindow> windows =
            new ConcurrentHashMap<>();

    private final Clock clock;

    public RateLimitService() {
        this(Clock.systemUTC());
    }

    public RateLimitService(Clock clock) {
        this.clock = clock;
    }

    public boolean allowRequest(String keyId, int rpmLimit) {

        RateLimitWindow window = windows.computeIfAbsent(
                keyId,
                key -> new RateLimitWindow(clock)
        );

        synchronized (window) {

            Instant now = Instant.now(clock);

            long elapsedSeconds = Duration.between(
                    window.getWindowStart(),
                    now
            ).getSeconds();

            if (elapsedSeconds >= WINDOW_SECONDS) {
                window.resetWindow();
            }

            int currentCount = window.getCount().incrementAndGet();

            return currentCount <= rpmLimit;
        }
    }
}

