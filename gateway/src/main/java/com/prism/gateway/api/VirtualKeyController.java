package com.prism.gateway.api;

import com.prism.gateway.api.dto.VirtualKeyCreateRequest;
import com.prism.gateway.api.dto.VirtualKeyCreateResponse;
import com.prism.gateway.application.service.VirtualKeyService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/virtual-keys")
public class VirtualKeyController {

    private final VirtualKeyService virtualKeyService;

    public VirtualKeyController(
            VirtualKeyService virtualKeyService) {
        this.virtualKeyService = virtualKeyService;
    }

    @PostMapping
    public VirtualKeyCreateResponse createVirtualKey(
            @Valid @RequestBody VirtualKeyCreateRequest request) {

        return virtualKeyService.create(request);
    }
}