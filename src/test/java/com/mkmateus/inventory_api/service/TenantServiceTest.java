package com.mkmateus.inventory_api.service;

import com.mkmateus.inventory_api.dto.request.CreateTenantRequest;
import com.mkmateus.inventory_api.exception.BusinessException;
import com.mkmateus.inventory_api.exception.DuplicateResourceException;
import com.mkmateus.inventory_api.repository.TenantRepository;
import com.mkmateus.inventory_api.tenant.TenantMigrator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantServiceTest {
    @Mock
    TenantRepository tenantRepository;
    @Mock
    DataSource dataSource;
    @Mock
    TenantMigrator tenantMigrator;

    @Test
    void rejeitaSlugDuplicado() {
        when(tenantRepository.existsBySlug("loja-tio")).thenReturn(true);
        TenantService service =
                new TenantService(tenantRepository, dataSource, tenantMigrator);

        assertThrows(DuplicateResourceException.class,
                () -> service.create(new CreateTenantRequest("Loja", "loja-tio")));
    }

    @Test
    void rejeitaSlugInseguroAntesDeCriarSchema() {
        TenantService service =
                new TenantService(tenantRepository, dataSource, tenantMigrator);

        assertThrows(BusinessException.class,
                () -> service.create(new CreateTenantRequest("Loja", "loja;DROP")));
    }
}
