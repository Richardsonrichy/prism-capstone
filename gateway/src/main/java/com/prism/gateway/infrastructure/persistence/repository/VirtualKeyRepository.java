package com.prism.gateway.infrastructure.persistence.repository;

import com.prism.gateway.domain.entity.VirtualKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VirtualKeyRepository
        extends JpaRepository<VirtualKey, Long> {

    Optional<VirtualKey> findByKeyHash(String keyHash);
}