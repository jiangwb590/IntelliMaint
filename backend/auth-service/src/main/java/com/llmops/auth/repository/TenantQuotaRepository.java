package com.llmops.auth.repository;

import com.llmops.auth.entity.TenantQuota;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface TenantQuotaRepository extends JpaRepository<TenantQuota, UUID> {

    Optional<TenantQuota> findByTenantId(UUID tenantId);
}
