package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.ComponentFaultRelation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ComponentFaultRelationRepository extends JpaRepository<ComponentFaultRelation, UUID> {

    List<ComponentFaultRelation> findByComponentId(UUID componentId);

    List<ComponentFaultRelation> findByFaultModeId(UUID faultModeId);

    List<ComponentFaultRelation> findByComponentIdIn(List<UUID> componentIds);
}
