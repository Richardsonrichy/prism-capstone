package com.prism.gateway.application.service;

import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.VirtualKeyRepository;
import com.prism.gateway.infrastructure.security.ApiKeyHasher;
import org.springframework.stereotype.Service;
import com.prism.gateway.application.exception.AuthenticationException;

@Service
public class AuthenticationService {

    private final VirtualKeyRepository virtualKeyRepository;
    private final ApiKeyHasher apiKeyHasher;

    public AuthenticationService(
            VirtualKeyRepository virtualKeyRepository,
            ApiKeyHasher apiKeyHasher) {

        this.virtualKeyRepository = virtualKeyRepository;
        this.apiKeyHasher = apiKeyHasher;
    }

    public VirtualKey authenticate(String apiKey) {

        String keyHash = apiKeyHasher.hash(apiKey);

        VirtualKey virtualKey =
                virtualKeyRepository.findByKeyHash(keyHash)
                        .orElseThrow(() ->
                                new AuthenticationException(
                                        "Invalid API key"));

        if (!virtualKey.getActive()) {
            throw new AuthenticationException(
                    "API key is inactive");
        }

        return virtualKey;
    }
}