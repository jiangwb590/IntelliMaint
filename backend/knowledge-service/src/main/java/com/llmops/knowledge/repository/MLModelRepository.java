package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.MLModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * ML模型Repository
 */
@Repository
public interface MLModelRepository extends JpaRepository<MLModel, UUID> {

    List<MLModel> findByWorkspaceId(UUID workspaceId);

    @Query("SELECT m FROM MLModel m WHERE m.workspaceId = :workspaceId AND m.isActive = true ORDER BY m.trainedAt DESC LIMIT 1")
    Optional<MLModel> findActiveModel(@Param("workspaceId") UUID workspaceId);

    @Query("SELECT m FROM MLModel m WHERE m.workspaceId = :workspaceId AND m.modelName = :modelName AND m.isActive = true")
    Optional<MLModel> findActiveModelByName(@Param("workspaceId") UUID workspaceId, @Param("modelName") String modelName);

    @Modifying
    @Query("UPDATE MLModel m SET m.isActive = false WHERE m.workspaceId = :workspaceId AND m.modelName = :modelName")
    void deactivateOtherModels(@Param("workspaceId") UUID workspaceId, @Param("modelName") String modelName);

    List<MLModel> findByWorkspaceIdAndModelNameOrderByTrainedAtDesc(UUID workspaceId, String modelName);
}
