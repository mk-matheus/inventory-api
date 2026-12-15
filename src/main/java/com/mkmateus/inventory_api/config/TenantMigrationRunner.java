package com.mkmateus.inventory_api.config;

import com.mkmateus.inventory_api.repository.TenantRepository;
import com.mkmateus.inventory_api.tenant.TenantMigrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@Order(2)
public class TenantMigrationRunner implements ApplicationRunner {

    private final TenantRepository tenantRepository;
    private final TenantMigrator tenantMigrator;

    @Override
    public void run(ApplicationArguments args) {
        tenantRepository.findAll().stream()
                .filter(tenant -> tenant.isActive())
                .forEach(tenant -> tenantMigrator.migrate(tenant.getSchemaName()));
        log.info("Active tenant migrations applied");
    }
}
