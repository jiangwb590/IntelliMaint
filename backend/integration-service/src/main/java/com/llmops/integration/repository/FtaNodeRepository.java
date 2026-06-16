package com.llmops.integration.repository;

import com.llmops.integration.entity.FtaNodeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * FTA故障树节点Repository
 */
@Repository
public interface FtaNodeRepository extends JpaRepository<FtaNodeEntity, UUID> {

    List<FtaNodeEntity> findByRcaIdOrderBySortOrderAsc(UUID rcaId);

    List<FtaNodeEntity> findByRcaIdAndParentIdIsNullOrderBySortOrderAsc(UUID rcaId);

    List<FtaNodeEntity> findByRcaIdAndParentIdOrderBySortOrderAsc(UUID rcaId, UUID parentId);

    void deleteByRcaId(UUID rcaId);
}
