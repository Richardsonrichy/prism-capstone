
package com.prism.gateway.api;
import com.prism.gateway.api.dto.VirtualKeyCreateRequest;
import com.prism.gateway.api.dto.VirtualKeyCreateResponse;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.prism.gateway.application.service.VirtualKeyService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VirtualKeyControllerTest {

    @Mock
    private VirtualKeyService virtualKeyService;

    @InjectMocks
    private VirtualKeyController virtualKeyController;

    
@Test
void createVirtualKey_shouldReturnServiceResponse() {
    // Arrange: create the request
    VirtualKeyCreateRequest request = new VirtualKeyCreateRequest();
    request.setName("test-key");
    request.setMonthlyBudgetUsd(new BigDecimal("100.00"));
    request.setRpmLimit(60);
    request.setTpmLimit(10000L);
    request.setCacheEnabled(true);
    request.setCacheThreshold(new BigDecimal("0.800"));

    // Arrange: prepare the response returned by the mock service
    Instant now = Instant.now();

    VirtualKeyCreateResponse expectedResponse =
            new VirtualKeyCreateResponse(
                    1L,
                    "test-key",
                    "prism-sk-test-secret",
                    now
            );

    when(virtualKeyService.create(any(VirtualKeyCreateRequest.class)))
            .thenReturn(expectedResponse);

    // Act: call the real controller
    VirtualKeyCreateResponse actualResponse =
            virtualKeyController.createVirtualKey(request);

    // Assert: verify the response
    assertSame(expectedResponse, actualResponse);
    assertEquals(1L, actualResponse.getId());
    assertEquals("test-key", actualResponse.getName());
    assertEquals("prism-sk-test-secret", actualResponse.getApiKey());
    assertEquals(now, actualResponse.getCreatedAt());

    // Verify that the controller called the service
    verify(virtualKeyService).create(request);
}

}
