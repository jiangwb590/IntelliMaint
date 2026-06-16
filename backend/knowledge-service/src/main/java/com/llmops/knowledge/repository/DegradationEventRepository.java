package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.DegradationEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface DegradationEventRepository extends JpaRepository<DegradationEvent, UUID> {

    List<DegradationEvent> findByEquipmentIdAndEventTimeBetweenOrderByEventTimeAsc(
            UUID equipmentId, LocalDateTime start, LocalDateTime end);

    List<DegradationEvent> findByEquipmentIdAndEventTypeOrderByEventTimeDesc(
            UUID equipmentId, String eventType);

    List<DegradationEvent> findByWorkspaceIdOrderByEventTimeDesc(UUID workspaceId);

    List<DegradationEvent> findByEquipmentIdOrderByEventTimeDesc(UUID equipmentId);
}
