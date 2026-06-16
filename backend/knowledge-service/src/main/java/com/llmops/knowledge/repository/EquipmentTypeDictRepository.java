package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.EquipmentTypeDict;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EquipmentTypeDictRepository extends JpaRepository<EquipmentTypeDict, UUID> {

    List<EquipmentTypeDict> findByIsActiveTrueOrderBySortOrderAsc();

    List<EquipmentTypeDict> findAllByOrderBySortOrderAsc();

    Optional<EquipmentTypeDict> findByCode(String code);

    boolean existsByCode(String code);
}
