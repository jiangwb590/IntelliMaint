package com.llmops.integration.repository;

import com.llmops.integration.entity.FloorEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FloorRepository extends JpaRepository<FloorEntity, UUID> {

    List<FloorEntity> findByWorkshopIdOrderByFloorNumber(UUID workshopId);

    Optional<FloorEntity> findByWorkshopIdAndFloorNumber(UUID workshopId, Integer floorNumber);

    long countByWorkshopId(UUID workshopId);

    void deleteByWorkshopId(UUID workshopId);
}
