package com.llmops.ai.prompt.repository;

import com.llmops.ai.prompt.entity.PromptVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PromptVersionRepository extends JpaRepository<PromptVersion, UUID> {

    /**
     * 查询模板的所有版本
     */
    List<PromptVersion> findByTemplateIdOrderByCreatedAtDesc(UUID templateId);

    /**
     * 根据模板和版本号查询
     */
    Optional<PromptVersion> findByTemplateIdAndVersion(UUID templateId, String version);

    /**
     * 查询默认版本
     */
    Optional<PromptVersion> findByTemplateIdAndIsDefaultTrue(UUID templateId);

    /**
     * 查询活跃版本
     */
    List<PromptVersion> findByTemplateIdAndStatus(UUID templateId, String status);

    /**
     * 检查版本号是否存在
     */
    boolean existsByTemplateIdAndVersion(UUID templateId, String version);

    /**
     * 设置默认版本
     */
    @Modifying
    @Query("UPDATE PromptVersion pv SET pv.isDefault = false WHERE pv.templateId = :templateId")
    void clearDefaultVersion(@Param("templateId") UUID templateId);

    @Modifying
    @Query("UPDATE PromptVersion pv SET pv.isDefault = true WHERE pv.id = :id")
    void setDefaultVersion(@Param("id") UUID id);

    /**
     * 更新流量占比
     */
    @Modifying
    @Query("UPDATE PromptVersion pv SET pv.trafficPercentage = :percentage WHERE pv.id = :id")
    void updateTrafficPercentage(@Param("id") UUID id, @Param("percentage") Integer percentage);

    /**
     * 获取最新的版本号
     */
    default String getNextVersion(UUID templateId) {
        List<PromptVersion> versions = findByTemplateIdOrderByCreatedAtDesc(templateId);
        if (versions.isEmpty()) {
            return "1.0.0";
        }

        // 解析最后一个版本号并递增
        String lastVersion = versions.get(0).getVersion();
        try {
            String[] parts = lastVersion.split("\\.");
            int major = Integer.parseInt(parts[0]);
            int minor = Integer.parseInt(parts[1]);
            int patch = Integer.parseInt(parts[2]);
            return String.format("%d.%d.%d", major, minor, patch + 1);
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    /**
     * 统计版本数量
     */
    Long countByTemplateId(UUID templateId);
}
