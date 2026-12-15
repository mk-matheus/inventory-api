package com.mkmateus.inventory_api.config;

import com.mkmateus.inventory_api.tenant.SchemaMultiTenantConnectionProvider;
import com.mkmateus.inventory_api.tenant.TenantSchemaResolver;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration
public class HibernateConfig {

    @Bean
    public HibernatePropertiesCustomizer hibernatePropertiesCustomizer(
            TenantSchemaResolver tenantSchemaResolver,
            SchemaMultiTenantConnectionProvider connectionProvider) {
        return (Map<String, Object> properties) -> {
            properties.put("hibernate.multiTenancy", "SCHEMA");
            properties.put("hibernate.tenant_identifier_resolver", tenantSchemaResolver);
            properties.put("hibernate.multi_tenant_connection_provider", connectionProvider);
            properties.put("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
        };
    }
}
