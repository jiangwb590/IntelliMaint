package com.llmops.knowledge.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "task_notification", indexes = {
        @Index(name = "idx_tn_workspace_receiver", columnList = "workspace_id,receiver"),
        @Index(name = "idx_tn_workspace_read", columnList = "workspace_id,read_flag"),
        @Index(name = "idx_tn_task", columnList = "task_id"),
        @Index(name = "idx_tn_dedupe", columnList = "dedupe_key")
})
public class TaskNotification extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Column(name = "case_id", nullable = false)
    private UUID caseId;

    @Column(name = "receiver", nullable = false, length = 100)
    private String receiver;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "level", length = 20)
    private String level = "INFO";

    @Column(name = "notification_type", length = 40)
    private String notificationType = "TASK_CREATED";

    @Column(name = "dedupe_key", length = 120, unique = true)
    private String dedupeKey;

    @Column(name = "read_flag", nullable = false)
    private Boolean readFlag = false;
}
