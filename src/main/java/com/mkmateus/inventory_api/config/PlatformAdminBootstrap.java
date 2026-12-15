package com.mkmateus.inventory_api.config;

import com.mkmateus.inventory_api.entity.PlatformAdmin;
import com.mkmateus.inventory_api.repository.PlatformAdminRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@Order(3)
public class PlatformAdminBootstrap implements ApplicationRunner {

    private final PlatformAdminRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public PlatformAdminBootstrap(
            PlatformAdminRepository repository,
            PasswordEncoder passwordEncoder,
            @Value("${bootstrap.platform-admin.email:}") String email,
            @Value("${bootstrap.platform-admin.password:}") String password) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() && password.isBlank()) {
            log.info("Platform admin bootstrap not configured");
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            throw new IllegalStateException(
                    "PLATFORM_ADMIN_EMAIL and PLATFORM_ADMIN_PASSWORD must be configured together");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException(
                    "PLATFORM_ADMIN_PASSWORD must be between 12 and 72 UTF-8 bytes");
        }
        if (repository.count() > 0) {
            log.info("Platform admin already exists; bootstrap skipped");
            return;
        }

        repository.save(PlatformAdmin.builder()
                .email(email.toLowerCase())
                .passwordHash(passwordEncoder.encode(password))
                .active(true)
                .build());
        log.warn("Created the initial platform administrator from environment configuration");
    }
}
