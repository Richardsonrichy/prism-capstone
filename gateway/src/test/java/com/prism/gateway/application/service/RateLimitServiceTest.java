
package com.prism.gateway.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZoneId;

class RateLimitServiceTest {

    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        rateLimitService = new RateLimitService();
    }

    @Test
    void shouldAllowRequestsWithinLimit() {
        assertTrue(rateLimitService.allowRequest("3", 3));
        assertTrue(rateLimitService.allowRequest("3", 3));
        assertTrue(rateLimitService.allowRequest("3", 3));
    }

    @Test
    void shouldRejectRequestWhenLimitIsExceeded() {
        rateLimitService.allowRequest("3", 3);
        rateLimitService.allowRequest("3", 3);
        rateLimitService.allowRequest("3", 3);

        assertFalse(rateLimitService.allowRequest("3", 3));
    }

    @Test
    void shouldTrackDifferentKeysIndependently() {
        assertTrue(rateLimitService.allowRequest("2", 1));
        assertFalse(rateLimitService.allowRequest("2", 1));

        assertTrue(rateLimitService.allowRequest("3", 1));
    }


    @Test
    void shouldResetWindowAfterSixtySeconds() {
        MutableClock clock = new MutableClock(
                Instant.parse("2026-10-17T07:00:00Z")
        );

        RateLimitService service = new RateLimitService(clock);

        assertTrue(service.allowRequest("3", 1));
        assertFalse(service.allowRequest("3", 1));

        clock.advance(Duration.ofSeconds(60));

        assertTrue(service.allowRequest("3", 1));
    }

    private static class MutableClock extends Clock {

        private Instant currentInstant;

        MutableClock(Instant initialInstant) {
            this.currentInstant = initialInstant;
        }

        void advance(Duration duration) {
            currentInstant = currentInstant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException(
                    "Only UTC is supported by this test clock"
            );
        }

        @Override
        public Instant instant() {
            return currentInstant;
        }
    }

}
