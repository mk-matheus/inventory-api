package com.mkmateus.inventory_api.service;

import com.mkmateus.inventory_api.dto.request.CreateUserRequest;
import com.mkmateus.inventory_api.entity.Role;
import com.mkmateus.inventory_api.entity.User;
import com.mkmateus.inventory_api.exception.BusinessException;
import com.mkmateus.inventory_api.exception.DuplicateResourceException;
import com.mkmateus.inventory_api.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @InjectMocks UserService service;

    @Test
    void hashesPasswordAndReturnsSafeUserDto() {
        var request = new CreateUserRequest("operator@example.test", "password123", Role.OPERATOR);
        when(userRepository.existsByEmailIgnoreCase(request.email())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(request);

        assertEquals(request.email(), response.email());
        assertEquals(Role.OPERATOR, response.role());
        verify(passwordEncoder).encode(request.password());
    }

    @Test
    void rejectsDuplicateEmailAndPlatformRoleAndListsUsers() {
        var duplicate = new CreateUserRequest("operator@example.test", "password123", Role.OPERATOR);
        when(userRepository.existsByEmailIgnoreCase(duplicate.email())).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.create(duplicate));
        assertThrows(BusinessException.class, () -> service.create(
                new CreateUserRequest("admin@example.test", "password123", Role.PLATFORM_ADMIN)));
        when(userRepository.findAll()).thenReturn(List.of(
                User.builder().email("operator@example.test").role(Role.OPERATOR).active(true).build()));
        assertEquals(1, service.findAll().size());
    }
}
