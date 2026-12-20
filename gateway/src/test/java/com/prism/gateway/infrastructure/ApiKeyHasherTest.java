
package com.prism.gateway.infrastructure.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApiKeyHasherTest {

    @Test
    void hash_returnsSameResultForSameInput() {
        ApiKeyHasher hasher = new ApiKeyHasher();

        String firstHash = hasher.hash("sample-api-key");
        String secondHash = hasher.hash("sample-api-key");

        assertEquals(firstHash, secondHash);
    }

    @Test
    void hash_returns64CharacterHexString() {
        ApiKeyHasher hasher = new ApiKeyHasher();

        String hash = hasher.hash("sample-api-key");

        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }
}
