package com.mkmateus.inventory_api.service;

import com.mkmateus.inventory_api.dto.request.CreateUserRequest;
import com.mkmateus.inventory_api.dto.response.UserResponse;
import com.mkmateus.inventory_api.entity.User;
import com.mkmateus.inventory_api.entity.Role;
import com.mkmateus.inventory_api.exception.DuplicateResourceException;
import com.mkmateus.inventory_api.exception.BusinessException;
import com.mkmateus.inventory_api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserResponse create(CreateUserRequest request) {
        if (request.role() == Role.PLATFORM_ADMIN) {
            throw new BusinessException(
                    "PLATFORM_ADMIN accounts are managed through the platform bootstrap");
        }
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateResourceException("Email já utilizado");
        }
        User user = User.builder()
                .email(request.email().toLowerCase())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(request.role())
                .active(true)
                .build();
        User saved = userRepository.save(user);
        return new UserResponse(saved.getId(), saved.getEmail(), saved.getRole(), saved.isActive());
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAll().stream()
                .map(user -> new UserResponse(user.getId(), user.getEmail(), user.getRole(), user.isActive()))
                .toList();
    }
}
