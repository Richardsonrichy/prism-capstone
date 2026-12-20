
package com.prism.gateway.application.service;

import com.prism.gateway.application.exception.AuthenticationException;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.VirtualKeyRepository;
import com.prism.gateway.infrastructure.security.ApiKeyHasher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private VirtualKeyRepository virtualKeyRepository;

    @Mock
    private ApiKeyHasher apiKeyHasher;

    @InjectMocks
    private AuthenticationService authenticationService;

    @Test
    void authenticate_shouldReturnVirtualKey_whenKeyIsValidAndActive() {
        // Test setup
        String rawApiKey = "sample-api-key";
        String keyHash = "sample-hash";

        VirtualKey virtualKey = new VirtualKey();
        virtualKey.setActive(true);

        when(apiKeyHasher.hash(rawApiKey)).thenReturn(keyHash);
        when(virtualKeyRepository.findByKeyHash(keyHash))
                .thenReturn(Optional.of(virtualKey));

        // Execute the method being tested
        VirtualKey result = authenticationService.authenticate(rawApiKey);

        // Verify the result
        assertSame(virtualKey, result);
        verify(apiKeyHasher).hash(rawApiKey);
        verify(virtualKeyRepository).findByKeyHash(keyHash);
    }

    
@Test
void authenticate_shouldThrowException_whenKeyDoesNotExist() {
    // Arrange
    String rawApiKey = "unknown-api-key";
    String keyHash = "unknown-hash";

    when(apiKeyHasher.hash(rawApiKey)).thenReturn(keyHash);

    when(virtualKeyRepository.findByKeyHash(keyHash))
            .thenReturn(Optional.empty());

    // Act and Assert
    AuthenticationException exception = assertThrows(
            AuthenticationException.class,
            () -> authenticationService.authenticate(rawApiKey)
    );

    assertEquals("Invalid API key", exception.getMessage());
}


@Test
void authenticate_shouldThrowException_whenKeyIsInactive() {
    // Arrange
    String rawApiKey = "inactive-api-key";
    String keyHash = "inactive-hash";

    VirtualKey virtualKey = new VirtualKey();
    virtualKey.setActive(false);

    when(apiKeyHasher.hash(rawApiKey)).thenReturn(keyHash);

    when(virtualKeyRepository.findByKeyHash(keyHash))
            .thenReturn(Optional.of(virtualKey));

    // Act and Assert
    AuthenticationException exception = assertThrows(
            AuthenticationException.class,
            () -> authenticationService.authenticate(rawApiKey)
    );

    assertEquals("API key is inactive", exception.getMessage());
}



}
