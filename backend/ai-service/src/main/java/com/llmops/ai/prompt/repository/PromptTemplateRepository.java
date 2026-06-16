package com.llmops.ai.prompt.repository;

import com.llmops.ai.prompt.entity.PromptTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PromptTemplateRepository extends JpaRepository<PromptTemplate, UUID> {

    /**
     * 根据工作空间查询
     */
    Page<PromptTemplate> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId, Pageable pageable);

    /**
     * 根据应用查询
     */
    List<PromptTemplate> findByAppIdOrderByCreatedAtDesc(UUID appId);

    /**
     * 根据key查询
     */
    Optional<PromptTemplate> findByWorkspaceIdAndPromptKey(UUID workspaceId, String promptKey);

    /**
     * 检查key是否存在
     */
    boolean existsByWorkspaceIdAndPromptKey(UUID workspaceId, String promptKey);

    /**
     * 搜索Prompt
     */
    @Query("SELECT p FROM PromptTemplate p WHERE p.workspaceId = :workspaceId AND " +
           "(p.name LIKE %:keyword% OR p.description LIKE %:keyword% OR p.promptKey LIKE %:keyword%)")
    Page<PromptTemplate> searchByWorkspace(@Param("workspaceId") UUID workspaceId,
                                            @Param("keyword") String keyword,
                                            Pageable pageable);

    /**
     * 更新当前版本
     */
    @Modifying
    @Query("UPDATE PromptTemplate p SET p.currentVersion = :version WHERE p.id = :id")
    void updateCurrentVersion(@Param("id") UUID id, @Param("version") String version);

    /**
     * 根据分类查询
     */
    List<PromptTemplate> findByWorkspaceIdAndCategory(UUID workspaceId, String category);
}
