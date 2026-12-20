
package com.prism.gateway.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class VirtualKeyCreateRequest {

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotNull
    @DecimalMin("0.000001")
    private BigDecimal monthlyBudgetUsd;

    @NotNull
    @Min(1)
    private Integer rpmLimit;

    @NotNull
    @Min(1)
    private Long tpmLimit;

    @NotNull
    private Boolean cacheEnabled;

    @DecimalMin("0.000")
    @DecimalMax("1.000")
    private BigDecimal cacheThreshold;

    private List<String> allowedModels =
            new ArrayList<>(List.of("fast", "smart", "auto"));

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

    public List<String> getAllowedModels() {
        return allowedModels;
    }

    public void setAllowedModels(List<String> allowedModels) {
        this.allowedModels = allowedModels;
    }
}