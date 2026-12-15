package com.mkmateus.inventory_api.controller;

import com.mkmateus.inventory_api.dto.request.LoginRequest;
import com.mkmateus.inventory_api.dto.response.LoginResponse;
import com.mkmateus.inventory_api.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticação")
public class AuthController {
    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "Autentica um usuário do tenant",
            description = "Requer o slug do tenant no header X-Tenant-ID.")
    @ApiResponse(responseCode = "200", description = "Token JWT emitido")
    @ApiResponse(responseCode = "401", description = "Credenciais inválidas")
    public ResponseEntity<LoginResponse> login(
            @RequestHeader("X-Tenant-ID") String tenant,
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.tenantLogin(request, tenant));
    }

    @PostMapping("/platform/login")
    @Operation(summary = "Autentica um administrador da plataforma")
    @ApiResponse(responseCode = "200", description = "Token JWT emitido")
    @ApiResponse(responseCode = "401", description = "Credenciais inválidas")
    public ResponseEntity<LoginResponse> platformLogin(
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.platformLogin(request));
    }
}
