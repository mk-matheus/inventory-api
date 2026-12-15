package com.mkmateus.inventory_api.repository;

import com.mkmateus.inventory_api.entity.PlatformAdmin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PlatformAdminRepository extends JpaRepository<PlatformAdmin, UUID> {
    Optional<PlatformAdmin> findByEmailIgnoreCaseAndActiveTrue(String email);
}
