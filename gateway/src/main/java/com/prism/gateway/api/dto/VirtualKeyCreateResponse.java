package com.prism.gateway.api.dto;

import java.time.Instant;

public class VirtualKeyCreateResponse {

    private Long id;
    private String name;
    private String apiKey;
    private Instant createdAt;

    public VirtualKeyCreateResponse(
            Long id,
            String name,
            String apiKey,
            Instant createdAt) {

        this.id = id;
        this.name = name;
        this.apiKey = apiKey;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getApiKey() {
        return apiKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}