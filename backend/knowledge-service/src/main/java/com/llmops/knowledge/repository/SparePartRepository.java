package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.SparePart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SparePartRepository extends JpaRepository<SparePart, UUID> {
    List<SparePart> findByEquipmentId(UUID equipmentId);
}
