package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.TaskNotificationDTO;
import com.llmops.knowledge.entity.FaultTask;
import com.llmops.knowledge.entity.TaskNotification;
import com.llmops.knowledge.repository.FaultTaskRepository;
import com.llmops.knowledge.repository.TaskNotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaskNotificationService {

 private static final String STATUS_DONE = "DONE";
 private static final String LEVEL_INFO = "INFO";
 private static final String LEVEL_WARN = "WARN";
 private static final String LEVEL_URGENT = "URGENT";

 private static final String TYPE_TASK_CREATED = "TASK_CREATED";
 private static final String TYPE_TASK_DUE_SOON = "TASK_DUE_SOON";
 private static final String TYPE_TASK_OVERDUE = "TASK_OVERDUE";
 private static final String TYPE_TASK_ESCALATION = "TASK_ESCALATION";

 private static final DateTimeFormatter HOUR_BUCKET = DateTimeFormatter.ofPattern("yyyyMMddHH");
 private static final DateTimeFormatter DAY_BUCKET = DateTimeFormatter.ofPattern("yyyyMMdd");

 private final TaskNotificationRepository repository;
 private final FaultTaskRepository faultTaskRepository;

 @Value("${c2.task-notification.scheduler-enabled:true}")
 private boolean schedulerEnabled;

 @Value("${c2.task-notification.due-soon-hours:2}")
 private int dueSoonHours;

 @Value("${c2.task-notification.escalation-enabled:true}")
 private boolean escalationEnabled;

 @Value("${c2.task-notification.escalation-level:WARN}")
 private String escalationLevel;

 @Transactional
 public void createTaskNotification(UUID workspaceId,
 UUID taskId,
 UUID caseId,
 String receiver,
 String title,
 String content,
 String level) {
 String dedupeKey = String.format("task-created:%s:%s", taskId, receiver);
 createNotification(workspaceId, taskId, caseId, receiver, title, content, level, TYPE_TASK_CREATED, dedupeKey);
 }

 public List<TaskNotificationDTO> list(UUID workspaceId, String receiver, boolean unreadOnly) {
 List<TaskNotification> records = unreadOnly
 ? repository.findByWorkspaceIdAndReceiverAndReadFlagOrderByCreatedAtDesc(workspaceId, receiver, false)
 : repository.findByWorkspaceIdAndReceiverOrderByCreatedAtDesc(workspaceId, receiver);

 return records.stream().map(this::toDTO).collect(Collectors.toList());
 }

 @Transactional
 public void markRead(UUID workspaceId, String receiver, UUID id) {
 TaskNotification notification = repository.findByIdAndWorkspaceIdAndReceiver(id, workspaceId, receiver)
 .orElseThrow(() -> new IllegalArgumentException("notification not found or no permission"));
 notification.setReadFlag(true);
 repository.save(notification);
 }

 @Transactional
 public int markReadAll(UUID workspaceId, String receiver) {
 List<TaskNotification> notifications = repository.findByWorkspaceIdAndReceiverAndReadFlag(workspaceId, receiver, false);
 for (TaskNotification notification : notifications) {
 notification.setReadFlag(true);
 }
 repository.saveAll(notifications);
 return notifications.size();
 }

 @Scheduled(cron = "${c2.task-notification.reminder-cron:0 */10 * * * *}")
 @Transactional
 public void scanTaskReminders() {
 if (!schedulerEnabled) {
 return;
 }

 LocalDateTime now = LocalDateTime.now();
 LocalDateTime dueSoonEnd = now.plusHours(Math.max(1, dueSoonHours));

 List<FaultTask> dueSoonTasks = faultTaskRepository.findByStatusNotAndDueAtBetween(STATUS_DONE, now, dueSoonEnd);
 for (FaultTask task : dueSoonTasks) {
 if (task.getAssignee() == null || task.getAssignee().isBlank()) {
 continue;
 }
 String dedupeKey = String.format("due-soon:%s:%s", task.getId(), HOUR_BUCKET.format(now));
 createNotification(
 task.getWorkspaceId(),
 task.getId(),
 task.getFaultCaseId(),
 task.getAssignee(),
 "任务临近截止",
 String.format("任务[%s]将在%s前到期，请尽快处理", task.getTitle(), task.getDueAt()),
 LEVEL_WARN,
 TYPE_TASK_DUE_SOON,
 dedupeKey
 );
 }

 List<FaultTask> overdueTasks = faultTaskRepository.findByStatusNotAndDueAtBefore(STATUS_DONE, now);
 for (FaultTask task : overdueTasks) {
 if (task.getAssignee() == null || task.getAssignee().isBlank()) {
 continue;
 }
 String dedupeKey = String.format("overdue:%s:%s", task.getId(), DAY_BUCKET.format(now));
 createNotification(
 task.getWorkspaceId(),
 task.getId(),
 task.getFaultCaseId(),
 task.getAssignee(),
 "任务已超时",
 String.format("任务[%s]已超时（截止%s），请立即处理", task.getTitle(), task.getDueAt()),
 LEVEL_URGENT,
 TYPE_TASK_OVERDUE,
 dedupeKey
 );

 if (escalationEnabled) {
 String escalationDedupeKey = String.format("escalation:%s:%s", task.getId(), HOUR_BUCKET.format(now));
 createNotification(
 task.getWorkspaceId(),
 task.getId(),
 task.getFaultCaseId(),
 task.getAssignee(),
 "任务升级提醒",
 String.format("任务[%s]持续超时，已触发升级提醒，请立即处理", task.getTitle()),
 escalationLevel,
 TYPE_TASK_ESCALATION,
 escalationDedupeKey
 );
 }
 }
 }

 private void createNotification(UUID workspaceId,
 UUID taskId,
 UUID caseId,
 String receiver,
 String title,
 String content,
 String level,
 String notificationType,
 String dedupeKey) {
 if (receiver == null || receiver.isBlank()) {
 return;
 }
 if (dedupeKey != null && !dedupeKey.isBlank() && repository.existsByDedupeKey(dedupeKey)) {
 return;
 }
 if (TYPE_TASK_CREATED.equals(notificationType)
 && repository.existsByWorkspaceIdAndTaskIdAndReceiver(workspaceId, taskId, receiver)) {
 return;
 }

 TaskNotification entity = new TaskNotification();
 entity.setWorkspaceId(workspaceId);
 entity.setTaskId(taskId);
 entity.setCaseId(caseId);
 entity.setReceiver(receiver);
 entity.setTitle(title);
 entity.setContent(content);
 entity.setLevel(level == null || level.isBlank() ? LEVEL_INFO : level);
 entity.setNotificationType(notificationType == null || notificationType.isBlank() ? TYPE_TASK_CREATED : notificationType);
 entity.setDedupeKey(dedupeKey);
 entity.setReadFlag(false);
 repository.save(entity);
 }

 private TaskNotificationDTO toDTO(TaskNotification entity) {
 TaskNotificationDTO dto = new TaskNotificationDTO();
 dto.setId(entity.getId());
 dto.setTaskId(entity.getTaskId());
 dto.setCaseId(entity.getCaseId());
 dto.setReceiver(entity.getReceiver());
 dto.setTitle(entity.getTitle());
 dto.setContent(entity.getContent());
 dto.setLevel(entity.getLevel());
 dto.setNotificationType(entity.getNotificationType());
 dto.setReadFlag(entity.getReadFlag());
 dto.setCreatedAt(entity.getCreatedAt());
 return dto;
 }
}
