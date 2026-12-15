package com.mkmateus.inventory_api.service;

import com.mkmateus.inventory_api.dto.request.LoginRequest;
import com.mkmateus.inventory_api.entity.PlatformAdmin;
import com.mkmateus.inventory_api.entity.Role;
import com.mkmateus.inventory_api.entity.User;
import com.mkmateus.inventory_api.repository.PlatformAdminRepository;
import com.mkmateus.inventory_api.repository.UserRepository;
import com.mkmateus.inventory_api.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UserRepository userRepository;
    @Mock PlatformAdminRepository platformAdminRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @InjectMocks AuthService service;

    @Test
    void authenticatesTenantUserWithTenantClaim() {
        var request = new LoginRequest("operator@example.test", "password");
        when(userRepository.findByEmailIgnoreCaseAndActiveTrue(request.email()))
                .thenReturn(Optional.of(User.builder().email(request.email())
                        .passwordHash("hash").role(Role.OPERATOR).active(true).build()));
        when(passwordEncoder.matches("password", "hash")).thenReturn(true);
        when(jwtService.generate(request.email(), "store", Role.OPERATOR.name()))
                .thenReturn("jwt");

        var result = service.tenantLogin(request, "store");

        assertEquals("jwt", result.token());
        assertEquals(Role.OPERATOR.name(), result.role());
        assertEquals("store", result.tenant());
    }

    @Test
    void authenticatesPlatformAdminAndRejectsBadCredentials() {
        var request = new LoginRequest("admin@example.test", "bad");
        when(platformAdminRepository.findByEmailIgnoreCaseAndActiveTrue(request.email()))
                .thenReturn(Optional.of(PlatformAdmin.builder()
                        .email(request.email()).passwordHash("hash").active(true).build()));
        when(passwordEncoder.matches("bad", "hash")).thenReturn(false);

        assertThrows(BadCredentialsException.class, () -> service.platformLogin(request));

        when(userRepository.findByEmailIgnoreCaseAndActiveTrue(request.email()))
                .thenReturn(Optional.empty());
        assertThrows(BadCredentialsException.class, () -> service.tenantLogin(request, "store"));
    }
}
