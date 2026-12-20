
package com.prism.gateway.api.controller;

import com.prism.gateway.api.dto.UsageSummaryResponse;
import com.prism.gateway.application.context.GatewayRequestContext;
import com.prism.gateway.application.service.UsageSummaryService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/usage")
public class UsageSummaryController {

    private final UsageSummaryService usageSummaryService;

    public UsageSummaryController(
            UsageSummaryService usageSummaryService
    ) {
        this.usageSummaryService = usageSummaryService;
    }

    @GetMapping("/summary")
    public ResponseEntity<UsageSummaryResponse> getUsageSummary(
            HttpServletRequest request
    ) {

        GatewayRequestContext context =
                (GatewayRequestContext) request.getAttribute(
                        "gatewayRequestContext"
                );

        UsageSummaryResponse summary =
                usageSummaryService.getUsageSummary(
                        context.getVirtualKey()
                );

        return ResponseEntity.ok(summary);
    }
}
