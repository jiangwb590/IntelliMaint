package com.llmops.integration.repository;

import com.llmops.integration.entity.InspectionCheckpointResultEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InspectionCheckpointResultRepository extends JpaRepository<InspectionCheckpointResultEntity, UUID> {

    List<InspectionCheckpointResultEntity> findByRecordIdOrderBySequenceAsc(UUID recordId);

    long countByRecordIdAndStatus(UUID recordId, String status);
}
