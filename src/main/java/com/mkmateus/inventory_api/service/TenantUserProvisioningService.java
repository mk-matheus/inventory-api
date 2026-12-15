package com.mkmateus.inventory_api.service;

import com.mkmateus.inventory_api.dto.request.CreateUserRequest;
import com.mkmateus.inventory_api.dto.response.UserResponse;
import com.mkmateus.inventory_api.exception.TenantNotFoundException;
import com.mkmateus.inventory_api.repository.TenantRepository;
import com.mkmateus.inventory_api.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TenantUserProvisioningService {
    private final TenantRepository tenantRepository;
    private final UserService userService;

    public UserResponse createFirstTenantUser(String tenantSlug, CreateUserRequest request) {
        var tenant = tenantRepository.findBySlugAndActiveTrue(tenantSlug)
                .orElseThrow(() -> new TenantNotFoundException(tenantSlug));
        try {
            TenantContext.setTenant(tenant.getSchemaName());
            return userService.create(request);
        } finally {
            TenantContext.clear();
        }
    }
}
