
package com.prism.gateway.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

public class RateLimitWindow {

    private final AtomicInteger count = new AtomicInteger(0);

    private final Clock clock;

    private volatile Instant windowStart;

    public RateLimitWindow(Clock clock) {
        this.clock = clock;
        this.windowStart = Instant.now(clock);
    }

    public AtomicInteger getCount() {
        return count;
    }

    public Instant getWindowStart() {
        return windowStart;
    }

    public void resetWindow() {
        count.set(0);
        windowStart = Instant.now(clock);
    }
}
