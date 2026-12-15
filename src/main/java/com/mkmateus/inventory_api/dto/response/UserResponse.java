package com.mkmateus.inventory_api.dto.response;

import com.mkmateus.inventory_api.entity.Role;

import java.util.UUID;

public record UserResponse(UUID id, String email, Role role, boolean active) {}
