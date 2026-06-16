package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.TaskNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TaskNotificationRepository extends JpaRepository<TaskNotification, UUID> {
    List<TaskNotification> findByWorkspaceIdAndReceiverOrderByCreatedAtDesc(UUID workspaceId, String receiver);

    List<TaskNotification> findByWorkspaceIdAndReceiverAndReadFlagOrderByCreatedAtDesc(UUID workspaceId, String receiver, Boolean readFlag);

    Optional<TaskNotification> findByIdAndWorkspaceIdAndReceiver(UUID id, UUID workspaceId, String receiver);

    List<TaskNotification> findByWorkspaceIdAndReceiverAndReadFlag(UUID workspaceId, String receiver, Boolean readFlag);

    boolean existsByWorkspaceIdAndTaskIdAndReceiver(UUID workspaceId, UUID taskId, String receiver);

    boolean existsByDedupeKey(String dedupeKey);
}
