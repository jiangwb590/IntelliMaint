package com.llmops.integration.repository;

import com.llmops.integration.entity.FiveWhyNodeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 5-Why分析节点Repository
 */
@Repository
public interface FiveWhyNodeRepository extends JpaRepository<FiveWhyNodeEntity, UUID> {

    List<FiveWhyNodeEntity> findByRcaIdOrderByWhyLevelAsc(UUID rcaId);

    void deleteByRcaId(UUID rcaId);
}
