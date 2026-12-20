package com.prism.gateway.infrastructure.persistence.repository;

import com.prism.gateway.domain.entity.SemanticCacheEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SemanticCacheRepository
        extends JpaRepository<SemanticCacheEntry, Long> {

    List<SemanticCacheEntry>
    findByVirtualKeyIdAndModelAndExpiresAtAfter(
            Long virtualKeyId,
            String model,
            Instant now
    );

    Optional<SemanticCacheEntry>
    findFirstByVirtualKeyIdAndModelAndPromptHashAndExpiresAtAfter(
            Long virtualKeyId,
            String model,
            String promptHash,
            Instant now
    );
}