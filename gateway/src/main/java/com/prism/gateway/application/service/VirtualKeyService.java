package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.VirtualKeyCreateRequest;
import com.prism.gateway.api.dto.VirtualKeyCreateResponse;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.VirtualKeyRepository;
import com.prism.gateway.infrastructure.security.ApiKeyHasher;
import org.springframework.stereotype.Service;
import com.prism.gateway.api.dto.VirtualKeyResponse;
import java.util.List;
import java.util.stream.Collectors;
import java.time.Instant;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.api.dto.VirtualKeyResponse;

import java.time.Instant;
import java.util.UUID;

@Service
public class VirtualKeyService {

    private final VirtualKeyRepository virtualKeyRepository;
    private final ApiKeyHasher apiKeyHasher;

    public VirtualKeyService(
            VirtualKeyRepository virtualKeyRepository,
            ApiKeyHasher apiKeyHasher) {

        this.virtualKeyRepository = virtualKeyRepository;
        this.apiKeyHasher = apiKeyHasher;
    }

    public VirtualKeyCreateResponse create(
            VirtualKeyCreateRequest request) {

        // 1. Generate the actual API key
        String secretKey =
                "prism-sk-" + UUID.randomUUID();

        // 2. Hash the API key
        String keyHash =
                apiKeyHasher.hash(secretKey);

        // 3. Create database entity
        VirtualKey virtualKey =
                new VirtualKey();

        // 4. Put values into the entity
        virtualKey.setKeyHash(keyHash);
        virtualKey.setName(request.getName());
        virtualKey.setAllowedModels(request.getAllowedModels());
        virtualKey.setMonthlyBudgetUsd(
                request.getMonthlyBudgetUsd());
        virtualKey.setRpmLimit(
                request.getRpmLimit());
        virtualKey.setTpmLimit(
                request.getTpmLimit());
        virtualKey.setCacheEnabled(
                request.getCacheEnabled());
        virtualKey.setCacheThreshold(
                request.getCacheThreshold());
        virtualKey.setActive(true);

        // 5. Set timestamps
        Instant now = Instant.now();

        virtualKey.setCreatedAt(now);
        virtualKey.setUpdatedAt(now);

        // 6. Save entity into MySQL
        VirtualKey savedVirtualKey =
                virtualKeyRepository.save(virtualKey);

        // 7. Create response
        return new VirtualKeyCreateResponse(
                savedVirtualKey.getId(),
                savedVirtualKey.getName(),
                secretKey,
                savedVirtualKey.getCreatedAt()
        );
    }
    public List<VirtualKeyResponse> getAllVirtualKeys() {

    return virtualKeyRepository.findAll()
            .stream()
            .map(key -> new VirtualKeyResponse(
                    key.getId(),
                    key.getName(),
                    key.getAllowedModels(),
                    key.getMonthlyBudgetUsd(),
                    key.getRpmLimit(),
                    key.getTpmLimit(),
                    key.getCacheEnabled(),
                    key.getCacheThreshold(),
                    key.getActive(),
                    key.getCreatedAt(),
                    key.getUpdatedAt()
            ))
            .collect(Collectors.toList());
}

public VirtualKeyResponse deactivateVirtualKey(Long id) {

    VirtualKey key = virtualKeyRepository.findById(id)
            .orElseThrow(() ->
                    new IllegalArgumentException(
                            "Virtual key not found: " + id
                    )
            );

    key.setActive(false);
    key.setUpdatedAt(Instant.now());

    VirtualKey updatedKey = virtualKeyRepository.save(key);

    return new VirtualKeyResponse(
            updatedKey.getId(),
            updatedKey.getName(),
            updatedKey.getAllowedModels(),
            updatedKey.getMonthlyBudgetUsd(),
            updatedKey.getRpmLimit(),
            updatedKey.getTpmLimit(),
            updatedKey.getCacheEnabled(),
            updatedKey.getCacheThreshold(),
            updatedKey.getActive(),
            updatedKey.getCreatedAt(),
            updatedKey.getUpdatedAt()
    );
}

}