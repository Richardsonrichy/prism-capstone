

package com.prism.gateway.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "usage_records",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_usage_records_request_id",
            columnNames = "request_id"
        )
    },
    indexes = {
        @Index(
            name = "idx_usage_records_key_created",
            columnList = "virtual_key_id, created_at"
        )
    }
)
public class Usage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "virtual_key_id", nullable = false)
    private Long virtualKeyId;

    @Column(name = "request_id", nullable = false, length = 100)
    private String requestId;

    @Column(length = 100)
    private String model;

    @Column(name = "requested_model", length = 100)
    private String requestedModel;

    @Column(name = "routing_tier", length = 30)
    private String routingTier;

    @Column(name = "routing_reason", length = 500)
    private String routingReason;

    @Column(name = "input_tokens", nullable = false)
    private Long inputTokens = 0L;

    @Column(name = "output_tokens", nullable = false)
    private Long outputTokens = 0L;

    @Column(
        name = "cost_usd",
        nullable = false,
        precision = 12,
        scale = 6
    )
    private BigDecimal costUsd = BigDecimal.ZERO;

    @Column(name = "provider_name", length = 100)
    private String providerName;

    @Column(name = "cache_hit", nullable = false)
    private boolean cacheHit = false;

    @Column(name = "fallback_used", nullable = false)
    private boolean fallbackUsed = false;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "SUCCESS";

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Long getVirtualKeyId() {
        return virtualKeyId;
    }

    public void setVirtualKeyId(Long virtualKeyId) {
        this.virtualKeyId = virtualKeyId;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public String getRequestedModel() { return requestedModel; }
    public void setRequestedModel(String requestedModel) { this.requestedModel = requestedModel; }

    public String getRoutingTier() { return routingTier; }
    public void setRoutingTier(String routingTier) { this.routingTier = routingTier; }

    public String getRoutingReason() { return routingReason; }
    public void setRoutingReason(String routingReason) { this.routingReason = routingReason; }

    public Long getInputTokens() {
        return inputTokens;
    }

    public void setInputTokens(Long inputTokens) {
        this.inputTokens = inputTokens;
    }

    public Long getOutputTokens() {
        return outputTokens;
    }

    public void setOutputTokens(Long outputTokens) {
        this.outputTokens = outputTokens;
    }

    public BigDecimal getCostUsd() {
        return costUsd;
    }

    public void setCostUsd(BigDecimal costUsd) {
        this.costUsd = costUsd;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public boolean isCacheHit() {
        return cacheHit;
    }

    public void setCacheHit(boolean cacheHit) {
        this.cacheHit = cacheHit;
    }

    public boolean isFallbackUsed() {
        return fallbackUsed;
    }

    public void setFallbackUsed(boolean fallbackUsed) {
        this.fallbackUsed = fallbackUsed;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getLatencyMs() {
        return latencyMs;
    }

    public void setLatencyMs(Long latencyMs) {
        this.latencyMs = latencyMs;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
