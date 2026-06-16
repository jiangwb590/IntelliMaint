package com.llmops.ai.repository;

import com.llmops.ai.entity.ModelProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ModelProviderRepository extends JpaRepository<ModelProvider, UUID> {

    List<ModelProvider> findByWorkspaceIdAndIsEnabledTrue(UUID workspaceId);

    List<ModelProvider> findByWorkspaceId(UUID workspaceId);
}
