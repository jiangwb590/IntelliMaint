package com.llmops.knowledge.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "fault_task", indexes = {
        @Index(name = "idx_fault_task_workspace", columnList = "workspace_id"),
        @Index(name = "idx_fault_task_case", columnList = "fault_case_id")
})
public class FaultTask extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "fault_case_id", nullable = false)
    private UUID faultCaseId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 100)
    private String assignee;

    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(length = 20)
    private String priority = "MEDIUM";

    @Column(length = 20)
    private String status = "TODO";
}
