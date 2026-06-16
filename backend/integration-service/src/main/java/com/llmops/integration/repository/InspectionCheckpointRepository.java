package com.llmops.integration.repository;

import com.llmops.integration.entity.InspectionCheckpointEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InspectionCheckpointRepository extends JpaRepository<InspectionCheckpointEntity, UUID> {

    List<InspectionCheckpointEntity> findByRouteIdOrderBySequenceAsc(UUID routeId);

    void deleteByRouteId(UUID routeId);
}
