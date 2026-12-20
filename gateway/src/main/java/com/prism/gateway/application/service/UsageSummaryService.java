
package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.UsageSummaryResponse;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.UsageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class UsageSummaryService {

    private final UsageRepository usageRepository;
    private final BudgetService budgetService;

    public UsageSummaryService(
            UsageRepository usageRepository,
            BudgetService budgetService
    ) {
        this.usageRepository = usageRepository;
        this.budgetService = budgetService;
    }

    public UsageSummaryResponse getUsageSummary(VirtualKey virtualKey) {

        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        Instant startOfMonth = today
                .withDayOfMonth(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant();

        Instant startOfNextMonth = today
                .withDayOfMonth(1)
                .plusMonths(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant();

        Long virtualKeyId = virtualKey.getId();

        Long totalRequests =
                usageRepository.countTotalRequests(
                        virtualKeyId,
                        startOfMonth,
                        startOfNextMonth
                );

        Long cacheHits = usageRepository.countCacheHits(
                virtualKeyId,
                startOfMonth,
                startOfNextMonth
        );

        Long cacheMisses = totalRequests - cacheHits;

        BigDecimal cacheHitRate = totalRequests == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(cacheHits)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(
                                BigDecimal.valueOf(totalRequests),
                                2,
                                RoundingMode.HALF_UP
                        );

        Long totalInputTokens =
                usageRepository.calculateTotalInputTokens(
                        virtualKeyId,
                        startOfMonth,
                        startOfNextMonth
                );

        Long totalOutputTokens =
                usageRepository.calculateTotalOutputTokens(
                        virtualKeyId,
                        startOfMonth,
                        startOfNextMonth
                );

        BigDecimal totalCostUsd =
                budgetService.getCurrentMonthSpend(virtualKey);

        BigDecimal monthlyBudgetUsd =
                virtualKey.getMonthlyBudgetUsd();

        BigDecimal remainingBudgetUsd =
                budgetService.getRemainingBudget(virtualKey);

        List<UsageSummaryResponse.ModelUsage> modelUsage =
                usageRepository.findUsageGroupedByModel(
                        virtualKeyId,
                        startOfMonth,
                        startOfNextMonth
                ).stream()
                .map(model -> new UsageSummaryResponse.ModelUsage(
                        model.getModel(),
                        model.getTotalRequests(),
                        model.getTotalInputTokens(),
                        model.getTotalOutputTokens(),
                        model.getTotalCostUsd()
                ))
                .toList();

        return new UsageSummaryResponse(
        virtualKey.getId(),
        virtualKey.getName(),
        totalRequests,
        totalInputTokens,
        totalOutputTokens,
        totalCostUsd,
        monthlyBudgetUsd,
        remainingBudgetUsd,
        modelUsage,
        cacheHits,
        cacheMisses,
        cacheHitRate
);
    }
}
