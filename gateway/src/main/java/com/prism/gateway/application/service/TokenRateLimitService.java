package com.prism.gateway.application.service;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenRateLimitService {

    private static final long WINDOW_SECONDS = 60;

    private final ConcurrentHashMap<String, TokenWindow> windows =
            new ConcurrentHashMap<>();

    private final Clock clock;

    public TokenRateLimitService() {
        this(Clock.systemUTC());
    }

    public TokenRateLimitService(Clock clock) {
        this.clock = clock;
    }

    public String reserveTokens(
            String keyId,
            long tpmLimit,
            long estimatedTokens) {

        if (tpmLimit <= 0) {
            throw new IllegalArgumentException(
                    "TPM limit must be greater than zero");
        }

        if (estimatedTokens <= 0) {
            throw new IllegalArgumentException(
                    "Estimated tokens must be greater than zero");
        }

        TokenWindow window = windows.computeIfAbsent(
                keyId, key -> new TokenWindow());

        synchronized (window) {

            Instant now = Instant.now(clock);

            removeExpiredReservations(window, now);

            long currentTokens = getTotalReservedTokens(window);

            if (estimatedTokens > tpmLimit
                    || currentTokens > tpmLimit - estimatedTokens) {
                return null;
            }

            String reservationId = UUID.randomUUID().toString();

            window.reservations.put(
                    reservationId,
                    new TokenReservation(now, estimatedTokens));

            return reservationId;
        }
    }

    public void reconcileTokens(
            String keyId,
            String reservationId,
            long actualTokens) {

        if (actualTokens < 0) {
            throw new IllegalArgumentException(
                    "Actual tokens cannot be negative");
        }

        TokenWindow window = windows.get(keyId);

        if (window == null) {
            return;
        }

        synchronized (window) {

            TokenReservation reservation =
                    window.reservations.get(reservationId);

            if (reservation == null) {
                return;
            }

            reservation.tokens = actualTokens;
            reservation.createdAt = Instant.now(clock);
            reservation.completed = true;
        }
    }

    public void releaseReservation(
            String keyId,
            String reservationId) {

        TokenWindow window = windows.get(keyId);

        if (window == null) {
            return;
        }

        synchronized (window) {
            window.reservations.remove(reservationId);
        }
    }

    private void removeExpiredReservations(
            TokenWindow window,
            Instant now) {

        window.reservations.entrySet().removeIf(entry -> {

            TokenReservation reservation = entry.getValue();

            // Never expire requests that are still in progress.
            if (!reservation.completed) {
                return false;
            }

            return Duration.between(
                    reservation.createdAt, now).getSeconds()
                    >= WINDOW_SECONDS;
        });
    }

    private long getTotalReservedTokens(TokenWindow window) {

        long total = 0;

        for (TokenReservation reservation :
                window.reservations.values()) {

            total = Math.addExact(total, reservation.tokens);
        }

        return total;
    }

    private static class TokenWindow {

        private final Map<String, TokenReservation> reservations =
                new HashMap<>();
    }

    private static class TokenReservation {

        private Instant createdAt;
        private long tokens;
        private boolean completed;

        private TokenReservation(
                Instant createdAt,
                long tokens) {

            this.createdAt = createdAt;
            this.tokens = tokens;
            this.completed = false;
        }
    }
}