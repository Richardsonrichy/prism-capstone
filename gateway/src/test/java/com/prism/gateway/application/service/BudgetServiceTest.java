
package com.prism.gateway.application.service;

import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.UsageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    @Mock
    private UsageRepository usageRepository;

    @InjectMocks
    private BudgetService budgetService;

    private VirtualKey virtualKey;

    @BeforeEach
    void setUp() {
        virtualKey = new VirtualKey();
        virtualKey.setMonthlyBudgetUsd(new BigDecimal("50.00"));
        virtualKey.setId(1L);
    }

    @Test
    void getRemainingBudget_shouldSubtractCurrentSpendFromBudget() {
        when(usageRepository.calculateTotalSpend(
                eq(1L), any(Instant.class), any(Instant.class)))
                .thenReturn(new BigDecimal("30.00"));

        BigDecimal remaining = budgetService.getRemainingBudget(virtualKey);

        assertEquals(0, remaining.compareTo(new BigDecimal("20.00")));
    }

    @Test
    void canAfford_shouldReturnTrueWhenCostFitsBudget() {
        when(usageRepository.calculateTotalSpend(
                eq(1L), any(Instant.class), any(Instant.class)))
                .thenReturn(new BigDecimal("30.00"));

        boolean allowed = budgetService.canAfford(
                virtualKey, new BigDecimal("10.00"));

        assertTrue(allowed);
    }

    @Test
    void canAfford_shouldReturnFalseWhenCostExceedsRemainingBudget() {
        when(usageRepository.calculateTotalSpend(
                eq(1L), any(Instant.class), any(Instant.class)))
                .thenReturn(new BigDecimal("30.00"));

        boolean allowed = budgetService.canAfford(
                virtualKey, new BigDecimal("25.00"));

        assertFalse(allowed);
    }

    @Test
    void canAfford_shouldReturnTrueWhenCostExactlyMatchesRemainingBudget() {
        when(usageRepository.calculateTotalSpend(
                eq(1L), any(Instant.class), any(Instant.class)))
                .thenReturn(new BigDecimal("30.00"));

        boolean allowed = budgetService.canAfford(
                virtualKey, new BigDecimal("20.00"));

        assertTrue(allowed);
    }

    @Test
    void canAfford_shouldRejectNegativeEstimatedCost() {
        assertThrows(
                IllegalArgumentException.class,
                () -> budgetService.canAfford(
                        virtualKey, new BigDecimal("-1.00"))
        );
    }

    @Test
    void canAfford_shouldRejectNullEstimatedCost() {
        assertThrows(
                IllegalArgumentException.class,
                () -> budgetService.canAfford(virtualKey, null)
        );
    }
    @Test
    void reserveBudget_shouldNotOverAdmitConcurrentRequests() throws Exception {
        virtualKey.setMonthlyBudgetUsd(new BigDecimal("50.00"));
        when(usageRepository.calculateTotalSpend(
                eq(1L), any(Instant.class), any(Instant.class)))
                .thenReturn(BigDecimal.ZERO);

        int workers = 20;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(workers);
        try {
            List<Future<Boolean>> attempts = new ArrayList<>();
            for (int i = 0; i < workers; i++) {
                attempts.add(executor.submit(() -> {
                    start.await();
                    return budgetService.reserveBudget(
                            virtualKey, new BigDecimal("10.00")
                    );
                }));
            }

            start.countDown();
            int accepted = 0;
            for (Future<Boolean> attempt : attempts) {
                if (attempt.get()) accepted++;
            }

            assertEquals(5, accepted,
                    "Only five $10 reservations fit in a $50 budget");
        } finally {
            executor.shutdownNow();
        }
    }

}
