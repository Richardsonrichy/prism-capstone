package com.prism.gateway.api;

import com.prism.gateway.api.dto.VirtualKeyResponse;
import com.prism.gateway.application.service.VirtualKeyService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@RestController
@RequestMapping("/admin/virtual-keys")
public class AdminVirtualKeyController {

    private final VirtualKeyService virtualKeyService;

    public AdminVirtualKeyController(
            VirtualKeyService virtualKeyService) {
        this.virtualKeyService = virtualKeyService;
    }

    @GetMapping
    public List<VirtualKeyResponse> getAllVirtualKeys() {
        return virtualKeyService.getAllVirtualKeys();
    }

    @PatchMapping("/{id}/deactivate")
public VirtualKeyResponse deactivateVirtualKey(
        @PathVariable Long id) {

    return virtualKeyService.deactivateVirtualKey(id);
}

}