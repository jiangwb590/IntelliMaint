package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.TrainingSample;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 训练样本Repository
 */
@Repository
public interface TrainingSampleRepository extends JpaRepository<TrainingSample, UUID> {

    List<TrainingSample> findByWorkspaceId(UUID workspaceId);

    @Query("SELECT t FROM TrainingSample t WHERE t.workspaceId = :workspaceId ORDER BY t.createdAt DESC")
    List<TrainingSample> findByWorkspaceIdOrderByCreatedAtDesc(@Param("workspaceId") UUID workspaceId);

    @Query("SELECT COUNT(t) FROM TrainingSample t WHERE t.workspaceId = :workspaceId")
    long countByWorkspaceId(@Param("workspaceId") UUID workspaceId);

    @Query("SELECT COUNT(t) FROM TrainingSample t WHERE t.workspaceId = :workspaceId AND t.faultOccurred = true")
    long countFaultSamples(@Param("workspaceId") UUID workspaceId);

    @Query("SELECT COUNT(t) FROM TrainingSample t WHERE t.workspaceId = :workspaceId AND t.faultOccurred = false")
    long countNormalSamples(@Param("workspaceId") UUID workspaceId);
}
