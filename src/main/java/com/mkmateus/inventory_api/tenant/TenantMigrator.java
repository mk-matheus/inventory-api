package com.mkmateus.inventory_api.tenant;

import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

@Slf4j
@Component
public class TenantMigrator {

    private final DataSource dataSource;

    public TenantMigrator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void migrate(String schemaName) {
        if (!schemaName.matches("^[a-z0-9_]+$")) {
            throw new IllegalArgumentException("Invalid tenant schema name");
        }
        log.info("Migrating tenant schema {}", schemaName);
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(schemaName)
                .locations("classpath:db/migration/tenants")
                .load()
                .migrate();
    }
}
