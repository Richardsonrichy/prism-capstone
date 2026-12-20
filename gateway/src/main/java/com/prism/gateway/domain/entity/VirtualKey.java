package com.prism.gateway.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.List;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "virtual_keys")
public class VirtualKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "key_hash", nullable = false, unique = true)
    private String keyHash;

    @Column(nullable = false, length = 100)
    private String name;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "allowed_models", nullable = false, columnDefinition = "json")
    private List<String> allowedModels;


    @Column(
        name = "monthly_budget_usd",
        nullable = false,
        precision = 12,
        scale = 6
    )
    private BigDecimal monthlyBudgetUsd;

    @Column(name = "rpm_limit", nullable = false)
    private Integer rpmLimit;

    @Column(name = "tpm_limit", nullable = false)
    private Long tpmLimit;

    @Column(name = "cache_enabled", nullable = false)
    private Boolean cacheEnabled;

    @Column(name = "cache_threshold", precision = 4, scale = 3)
    private BigDecimal cacheThreshold;

    @Column(nullable = false)
    private Boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

   public Long getId() {
    return id;
}

public void setId(Long id) {
    this.id = id;
}

public String getKeyHash() {
    return keyHash;
}

public void setKeyHash(String keyHash) {
    this.keyHash = keyHash;
}

public String getName() {
    return name;
}

public void setName(String name) {
    this.name = name;
}

public BigDecimal getMonthlyBudgetUsd() {
    return monthlyBudgetUsd;
}

public void setMonthlyBudgetUsd(BigDecimal monthlyBudgetUsd) {
    this.monthlyBudgetUsd = monthlyBudgetUsd;
}

public Integer getRpmLimit() {
    return rpmLimit;
}

public void setRpmLimit(Integer rpmLimit) {
    this.rpmLimit = rpmLimit;
}

public Long getTpmLimit() {
    return tpmLimit;
}

public void setTpmLimit(Long tpmLimit) {
    this.tpmLimit = tpmLimit;
}

public Boolean getCacheEnabled() {
    return cacheEnabled;
}

public void setCacheEnabled(Boolean cacheEnabled) {
    this.cacheEnabled = cacheEnabled;
}

public BigDecimal getCacheThreshold() {
    return cacheThreshold;
}

public void setCacheThreshold(BigDecimal cacheThreshold) {
    this.cacheThreshold = cacheThreshold;
}

public Boolean getActive() {
    return active;
}

public void setActive(Boolean active) {
    this.active = active;
}

public Instant getCreatedAt() {
    return createdAt;
}

public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
}

public Instant getUpdatedAt() {
    return updatedAt;
}

public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
}

    public List<String> getAllowedModels() {
        return allowedModels;
    }

    public void setAllowedModels(List<String> allowedModels) {
        this.allowedModels = allowedModels;
    }
}
