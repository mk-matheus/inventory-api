package com.mkmateus.inventory_api.controller;

import com.mkmateus.inventory_api.dto.request.CreateTenantRequest;
import com.mkmateus.inventory_api.dto.response.TenantResponse;
import com.mkmateus.inventory_api.service.TenantService;
import com.mkmateus.inventory_api.service.TenantUserProvisioningService;
import com.mkmateus.inventory_api.dto.request.CreateUserRequest;
import com.mkmateus.inventory_api.dto.response.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/tenants")
@RequiredArgsConstructor
@Tag(name = "Tenants")
public class TenantController {

    private final TenantService tenantService;
    private final TenantUserProvisioningService tenantUserProvisioningService;

    @PostMapping
    @Operation(summary = "Cria um tenant e aplica as migrations")
    @ApiResponse(responseCode = "201", description = "Tenant criado")
    @ApiResponse(responseCode = "403", description = "Apenas PLATFORM_ADMIN")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<TenantResponse> create(@Valid @RequestBody CreateTenantRequest request) {
        TenantResponse response = tenantService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @Operation(summary = "Lista tenants da plataforma")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<List<TenantResponse>> findAll() {
        return ResponseEntity.ok(tenantService.findAll());
    }

    @PostMapping("/{tenantSlug}/users")
    @Operation(summary = "Provisiona o primeiro usuário de um tenant")
    @ApiResponse(responseCode = "201", description = "Usuário criado")
    @ApiResponse(responseCode = "403", description = "Apenas PLATFORM_ADMIN")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<UserResponse> createTenantUser(
            @PathVariable String tenantSlug,
            @Valid @RequestBody CreateUserRequest request) {
        var response = tenantUserProvisioningService.createFirstTenantUser(tenantSlug, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }
}
