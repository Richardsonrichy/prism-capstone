

package com.prism.gateway.infrastructure.persistence.repository;

import com.prism.gateway.domain.entity.Usage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface UsageRepository extends JpaRepository<Usage, Long> {

    @Query("""
        SELECT COALESCE(SUM(u.costUsd), 0)
        FROM Usage u
        WHERE u.virtualKeyId = :virtualKeyId
          AND u.createdAt >= :startTime
          AND u.createdAt < :endTime
        """)
    BigDecimal calculateTotalSpend(
            @Param("virtualKeyId") Long virtualKeyId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );

    // Count ALL recorded requests, including rejected requests.
    @Query("""
        SELECT COUNT(u)
        FROM Usage u
        WHERE u.virtualKeyId = :virtualKeyId
          AND u.createdAt >= :startTime
          AND u.createdAt < :endTime
        """)
    Long countTotalRequests(
            @Param("virtualKeyId") Long virtualKeyId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );

    @Query("""
        SELECT COALESCE(SUM(u.inputTokens), 0)
        FROM Usage u
        WHERE u.virtualKeyId = :virtualKeyId
          AND u.createdAt >= :startTime
          AND u.createdAt < :endTime
        """)
    Long calculateTotalInputTokens(
            @Param("virtualKeyId") Long virtualKeyId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );

    @Query("""
        SELECT COALESCE(SUM(u.outputTokens), 0)
        FROM Usage u
        WHERE u.virtualKeyId = :virtualKeyId
          AND u.createdAt >= :startTime
          AND u.createdAt < :endTime
        """)
    Long calculateTotalOutputTokens(
            @Param("virtualKeyId") Long virtualKeyId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );

    @Query("""
        SELECT COUNT(u)
        FROM Usage u
        WHERE u.virtualKeyId = :virtualKeyId
          AND u.cacheHit = true
          AND u.createdAt >= :startTime
          AND u.createdAt < :endTime
        """)
    Long countCacheHits(
            @Param("virtualKeyId") Long virtualKeyId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );

    @Query("""
        SELECT
            u.model AS model,
            COUNT(u) AS totalRequests,
            COALESCE(SUM(u.inputTokens), 0) AS totalInputTokens,
            COALESCE(SUM(u.outputTokens), 0) AS totalOutputTokens,
            COALESCE(SUM(u.costUsd), 0) AS totalCostUsd
        FROM Usage u
        WHERE u.virtualKeyId = :virtualKeyId
          AND u.createdAt >= :startTime
          AND u.createdAt < :endTime
        GROUP BY u.model
        ORDER BY SUM(u.costUsd) DESC
        """)
    List<ModelUsageProjection> findUsageGroupedByModel(
            @Param("virtualKeyId") Long virtualKeyId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );

    // Retrieve request logs for a specific virtual API key.
    // Newest requests appear first.
    List<Usage> findByVirtualKeyIdOrderByCreatedAtDesc(
            Long virtualKeyId
    );

    interface ModelUsageProjection {

        String getModel();

        Long getTotalRequests();

        Long getTotalInputTokens();

        Long getTotalOutputTokens();

        BigDecimal getTotalCostUsd();
    }
}
