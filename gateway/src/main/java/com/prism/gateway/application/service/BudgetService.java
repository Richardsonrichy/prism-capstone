package com.prism.gateway.application.service;

import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.UsageRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class BudgetService {

    private final UsageRepository usageRepository;
    private final ConcurrentHashMap<Long, ReservationState> reservations =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, ReentrantLock> locks =
            new ConcurrentHashMap<>();

    public BudgetService(UsageRepository usageRepository) {
        this.usageRepository = usageRepository;
    }

    public BigDecimal getCurrentMonthSpend(VirtualKey virtualKey) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant startOfMonth = today.withDayOfMonth(1)
                .atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant startOfNextMonth = today.withDayOfMonth(1)
                .plusMonths(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        return usageRepository.calculateTotalSpend(
                virtualKey.getId(), startOfMonth, startOfNextMonth
        );
    }

    public BigDecimal getRemainingBudget(VirtualKey virtualKey) {
        return virtualKey.getMonthlyBudgetUsd()
                .subtract(getCurrentMonthSpend(virtualKey));
    }

    /**
     * Atomically reserves estimated spend before an upstream call.
     * Reservations prevent concurrent requests from all observing the
     * same remaining budget and over-admitting. This is single-instance
     * safe; a multi-instance deployment must move reservations to MySQL/Redis.
     */
    public boolean reserveBudget(VirtualKey key, BigDecimal estimate) {
        validateEstimate(estimate);
        Long id = key.getId();
        ReentrantLock lock = locks.computeIfAbsent(id, ignored -> new ReentrantLock());
        lock.lock();
        try {
            YearMonth month = YearMonth.now(ZoneOffset.UTC);
            ReservationState state = reservations.computeIfAbsent(
                    id, ignored -> new ReservationState(month)
            );
            if (!state.month.equals(month)) {
                state.month = month;
                state.reserved = BigDecimal.ZERO;
            }

            BigDecimal committed = getCurrentMonthSpend(key);
            BigDecimal available = key.getMonthlyBudgetUsd()
                    .subtract(committed)
                    .subtract(state.reserved);

            if (available.compareTo(estimate) < 0) {
                return false;
            }

            state.reserved = state.reserved.add(estimate);
            return true;
        } finally {
            lock.unlock();
        }
    }

    public void releaseReservation(VirtualKey key, BigDecimal estimate) {
        if (key == null || key.getId() == null || estimate == null) return;
        ReentrantLock lock = locks.computeIfAbsent(
                key.getId(), ignored -> new ReentrantLock()
        );
        lock.lock();
        try {
            ReservationState state = reservations.get(key.getId());
            if (state != null) {
                state.reserved = state.reserved.subtract(estimate).max(BigDecimal.ZERO);
            }
        } finally {
            lock.unlock();
        }
    }

    public boolean canAfford(VirtualKey key, BigDecimal estimate) {
        validateEstimate(estimate);
        return getRemainingBudget(key).compareTo(estimate) >= 0;
    }

    private void validateEstimate(BigDecimal estimate) {
        if (estimate == null || estimate.signum() < 0) {
            throw new IllegalArgumentException(
                    "Estimated cost must be zero or positive"
            );
        }
    }

    private static final class ReservationState {
        private YearMonth month;
        private BigDecimal reserved = BigDecimal.ZERO;

        private ReservationState(YearMonth month) {
            this.month = month;
        }
    }
}
