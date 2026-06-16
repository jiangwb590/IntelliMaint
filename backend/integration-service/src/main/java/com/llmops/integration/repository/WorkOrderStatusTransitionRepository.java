package com.llmops.integration.repository;

import com.llmops.integration.entity.WorkOrderStatusTransitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * 工单状态流转记录 Repository
 */
public interface WorkOrderStatusTransitionRepository extends JpaRepository<WorkOrderStatusTransitionEntity, UUID> {

    List<WorkOrderStatusTransitionEntity> findByWorkOrderIdOrderByCreatedAtAsc(UUID workOrderId);
}
