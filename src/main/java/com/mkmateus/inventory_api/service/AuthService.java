package com.mkmateus.inventory_api.service;

import com.mkmateus.inventory_api.dto.request.LoginRequest;
import com.mkmateus.inventory_api.dto.response.LoginResponse;
import com.mkmateus.inventory_api.entity.Role;
import com.mkmateus.inventory_api.repository.PlatformAdminRepository;
import com.mkmateus.inventory_api.repository.UserRepository;
import com.mkmateus.inventory_api.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public LoginResponse tenantLogin(LoginRequest request, String tenantSlug) {
        var user = userRepository.findByEmailIgnoreCaseAndActiveTrue(request.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid credentials");
        }
        String token = jwtService.generate(user.getEmail(), tenantSlug, user.getRole().name());
        return new LoginResponse(token, user.getRole().name(), tenantSlug);
    }

    public LoginResponse platformLogin(LoginRequest request) {
        var admin = platformAdminRepository.findByEmailIgnoreCaseAndActiveTrue(request.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        if (!passwordEncoder.matches(request.password(), admin.getPasswordHash())) {
            throw new BadCredentialsException("Invalid credentials");
        }
        String token = jwtService.generate(admin.getEmail(), "public", Role.PLATFORM_ADMIN.name());
        return new LoginResponse(token, Role.PLATFORM_ADMIN.name(), "public");
    }
}
