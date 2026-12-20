
package com.prism.gateway.api;

import com.prism.gateway.api.dto.RequestLogResponse;
import com.prism.gateway.application.context.GatewayRequestContext;
import com.prism.gateway.application.service.RequestLogService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/usage")
public class RequestLogController {

    private final RequestLogService requestLogService;

    public RequestLogController(RequestLogService requestLogService) {
        this.requestLogService = requestLogService;
    }

    @GetMapping("/logs")
    public ResponseEntity<List<RequestLogResponse>> getRequestLogs(
            HttpServletRequest request
    ) {

        GatewayRequestContext context =
                (GatewayRequestContext) request.getAttribute(
                        "gatewayRequestContext"
                );

        Long virtualKeyId = context.getVirtualKey().getId();

        List<RequestLogResponse> logs =
                requestLogService.getRequestLogs(virtualKeyId);

        return ResponseEntity.ok(logs);
    }
}
