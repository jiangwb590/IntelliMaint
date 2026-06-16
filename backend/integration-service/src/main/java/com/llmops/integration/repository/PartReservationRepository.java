package com.llmops.integration.repository;

import com.llmops.integration.entity.PartReservationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * 备件预留 Repository
 */
public interface PartReservationRepository extends JpaRepository<PartReservationEntity, UUID> {

    List<PartReservationEntity> findByWorkOrderIdOrderByCreatedAtAsc(UUID workOrderId);

    List<PartReservationEntity> findByPartIdAndStatus(UUID partId, PartReservationEntity.ReservationStatus status);

    List<PartReservationEntity> findByWorkspaceIdAndStatus(UUID workspaceId, PartReservationEntity.ReservationStatus status);
}
