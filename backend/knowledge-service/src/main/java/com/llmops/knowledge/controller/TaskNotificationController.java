package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.TaskNotificationDTO;
import com.llmops.knowledge.service.TaskNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/task-notifications")
@RequiredArgsConstructor
public class TaskNotificationController {

 private final TaskNotificationService taskNotificationService;

 @GetMapping
 public Result<List<TaskNotificationDTO>> list(@RequestParam(required = false, defaultValue = "false") boolean unreadOnly) {
 return Result.success(taskNotificationService.list(
 AppRequestContextHolder.requireWorkspaceId(),
 AppRequestContextHolder.requireUserId(),
 unreadOnly));
 }

 @PostMapping("/{id}/read")
 public Result<Void> read(@PathVariable java.util.UUID id) {
 taskNotificationService.markRead(
 AppRequestContextHolder.requireWorkspaceId(),
 AppRequestContextHolder.requireUserId(),
 id);
 return Result.success();
 }

 @PostMapping("/read-all")
 public Result<Integer> readAll() {
 return Result.success(taskNotificationService.markReadAll(
 AppRequestContextHolder.requireWorkspaceId(),
 AppRequestContextHolder.requireUserId()));
 }
}
