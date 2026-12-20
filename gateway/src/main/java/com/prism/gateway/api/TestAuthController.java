
package com.prism.gateway.api;

import com.prism.gateway.application.context.GatewayRequestContext;
import com.prism.gateway.domain.entity.VirtualKey;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TestAuthController {

    @GetMapping("/test-auth")
    public String testAuthentication(
            HttpServletRequest request) {

        GatewayRequestContext context =
                (GatewayRequestContext) request.getAttribute(
                        "gatewayRequestContext");

        VirtualKey virtualKey = context.getVirtualKey();

        String requestId = context.getRequestId();

        return "Authenticated successfully. "
                + "Virtual Key ID: " + virtualKey.getId()
                + ", Request ID: " + requestId;
    }
}
