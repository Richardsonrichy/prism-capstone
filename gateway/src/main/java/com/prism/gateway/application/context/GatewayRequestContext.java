package com.prism.gateway.application.context;

import com.prism.gateway.domain.entity.VirtualKey;

public class GatewayRequestContext {

    private final VirtualKey virtualKey;
    private final String requestId;
    private String requestedModel;
    private String routingTier;
    private String routingReason;

    public GatewayRequestContext(VirtualKey virtualKey, String requestId) {
        this.virtualKey = virtualKey;
        this.requestId = requestId;
    }

    public VirtualKey getVirtualKey() { return virtualKey; }
    public String getRequestId() { return requestId; }
    public String getRequestedModel() { return requestedModel; }
    public String getRoutingTier() { return routingTier; }
    public String getRoutingReason() { return routingReason; }

    public void setRoutingDecision(
            String requestedModel,
            String routingTier,
            String routingReason
    ) {
        this.requestedModel = requestedModel;
        this.routingTier = routingTier;
        this.routingReason = routingReason;
    }
}
