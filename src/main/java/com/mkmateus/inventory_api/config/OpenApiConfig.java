package com.mkmateus.inventory_api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import org.springdoc.core.customizers.OperationCustomizer;
import com.mkmateus.inventory_api.controller.AuthController;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info().title("Inventory API")
                        .description("API REST multi-tenant de categorias, produtos e estoque")
                        .version("1.0.0"))
                .components(new Components().addSecuritySchemes(
                        "bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    @Bean
    public OperationCustomizer tenantHeaderCustomizer() {
        return (operation, handlerMethod) -> {
            operation.addParametersItem(new HeaderParameter()
                    .name("X-Tenant-ID")
                    .required(handlerMethod.getBeanType() == AuthController.class
                            && handlerMethod.getMethod().getName().equals("login"))
                    .description("Slug do tenant (obrigatório exceto login de plataforma e gestão de tenants)")
                    .example("loja-tio"));
            if (handlerMethod.getBeanType() == AuthController.class) {
                operation.setSecurity(java.util.List.of());
            }
            return operation;
        };
    }
}
