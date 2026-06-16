package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.EquipmentDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EquipmentDocumentRepository extends JpaRepository<EquipmentDocument, UUID> {
    List<EquipmentDocument> findByEquipmentId(UUID equipmentId);
}
