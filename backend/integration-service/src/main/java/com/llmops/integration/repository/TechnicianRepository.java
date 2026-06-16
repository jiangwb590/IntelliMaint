package com.llmops.integration.repository;

import com.llmops.integration.entity.TechnicianEntity;
import com.llmops.integration.entity.TechnicianEntity.WorkStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TechnicianRepository extends JpaRepository<TechnicianEntity, UUID> {

    List<TechnicianEntity> findByStatus(WorkStatus status);

    Optional<TechnicianEntity> findByEmployeeCode(String employeeCode);

    List<TechnicianEntity> findByWorkspaceId(UUID workspaceId);

    long countByStatus(WorkStatus status);
}
