
package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.VirtualKeyCreateRequest;
import com.prism.gateway.api.dto.VirtualKeyCreateResponse;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.VirtualKeyRepository;
import com.prism.gateway.infrastructure.security.ApiKeyHasher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VirtualKeyServiceTest {

    @Mock
    private VirtualKeyRepository virtualKeyRepository;

    @Mock
    private ApiKeyHasher apiKeyHasher;

    @InjectMocks
    private VirtualKeyService virtualKeyService;

    @Test
    void create_shouldSaveHashedKeyAndReturnSecret() {
        // Arrange: create the request
        VirtualKeyCreateRequest request = new VirtualKeyCreateRequest();
        request.setName("test-key");
        request.setMonthlyBudgetUsd(new BigDecimal("100.00"));
        request.setRpmLimit(60);
        request.setTpmLimit(10000L);
        request.setCacheEnabled(true);
        request.setCacheThreshold(new BigDecimal("0.800"));

        // Arrange: configure the hasher mock
        when(apiKeyHasher.hash(any(String.class)))
                .thenReturn("test-hash");

        // Arrange: simulate saving the entity
        when(virtualKeyRepository.save(any(VirtualKey.class)))
                .thenAnswer(invocation -> {
                    VirtualKey entity = invocation.getArgument(0);
                    entity.setId(1L);
                    return entity;
                });

        // Act: call the real service
        VirtualKeyCreateResponse response =
                virtualKeyService.create(request);

        // Capture the entity passed to the repository
        ArgumentCaptor<VirtualKey> captor =
                ArgumentCaptor.forClass(VirtualKey.class);

        verify(virtualKeyRepository).save(captor.capture());
        VirtualKey savedEntity = captor.getValue();

        // Assert: verify the stored entity
        assertEquals("test-hash", savedEntity.getKeyHash());
        assertEquals("test-key", savedEntity.getName());
        assertEquals(new BigDecimal("100.00"),
                savedEntity.getMonthlyBudgetUsd());
        assertTrue(savedEntity.getActive());
        assertNotNull(savedEntity.getCreatedAt());
        assertNotNull(savedEntity.getUpdatedAt());

        // Assert: verify the response
        assertEquals(1L, response.getId());
        assertEquals("test-key", response.getName());
        assertTrue(response.getApiKey().startsWith("prism-sk-"));
        assertNotNull(response.getCreatedAt());

        // Verify the generated secret was hashed
        verify(apiKeyHasher).hash(response.getApiKey());
    }
}
