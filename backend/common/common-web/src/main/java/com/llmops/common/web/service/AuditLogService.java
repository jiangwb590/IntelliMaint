package com.llmops.common.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.common.web.entity.AuditLog;
import com.llmops.common.web.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.llmops.common.web.repository.AuditLogSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 审计日志服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    /**
     * 记录审计日志（异步）
     */
    @Async
    @Transactional
    public void logAsync(AuditLog auditLog) {
        try {
            auditLogRepository.save(auditLog);
        } catch (Exception e) {
            log.error("保存审计日志失败", e);
        }
    }

    /**
     * 记录审计日志（同步）
     */
    @Transactional
    public AuditLog log(AuditLog auditLog) {
        return auditLogRepository.save(auditLog);
    }

    /**
     * 创建审计日志构建器
     */
    public AuditLogBuilder builder() {
        return new AuditLogBuilder(this);
    }

    /**
     * 查询审计日志（使用 Specification 动态构建条件，避免 PostgreSQL null 参数类型推断错误）
     */
    public Page<AuditLog> search(UUID workspaceId, String userId, String action,
                                  String resourceType, String result,
                                  LocalDateTime startTime, LocalDateTime endTime,
                                  Pageable pageable) {
        Specification<AuditLog> spec = AuditLogSpecification.search(
                workspaceId, userId, action, resourceType, result, startTime, endTime);
        return auditLogRepository.findAll(spec, pageable);
    }

    /**
     * 根据工作空间查询
     */
    public Page<AuditLog> findByWorkspace(UUID workspaceId, Pageable pageable) {
        return auditLogRepository.findByWorkspaceId(workspaceId, pageable);
    }

    /**
     * 根据用户查询
     */
    public Page<AuditLog> findByUser(String userId, Pageable pageable) {
        return auditLogRepository.findByUserId(userId, pageable);
    }

    /**
     * 根据资源查询
     */
    public Page<AuditLog> findByResource(String resourceType, UUID resourceId, Pageable pageable) {
        return auditLogRepository.findByResourceTypeAndResourceId(resourceType, resourceId, pageable);
    }

    /**
     * 根据ID查询
     */
    public Optional<AuditLog> findById(UUID id) {
        return auditLogRepository.findById(id);
    }

    /**
     * 统计操作次数
     */
    public Long countOperations(UUID workspaceId, LocalDateTime startTime, LocalDateTime endTime) {
        return auditLogRepository.countByWorkspaceIdAndTimeRange(workspaceId, startTime, endTime);
    }

    /**
     * 按操作类型统计
     */
    public Map<String, Long> countByAction(UUID workspaceId, LocalDateTime startTime, LocalDateTime endTime) {
        List<Object[]> results = auditLogRepository.countByAction(workspaceId, startTime, endTime);
        Map<String, Long> map = new LinkedHashMap<>();
        for (Object[] row : results) {
            map.put((String) row[0], (Long) row[1]);
        }
        return map;
    }

    /**
     * 清理过期日志
     */
    @Transactional
    public int cleanOldLogs(int daysToKeep) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(daysToKeep);
        auditLogRepository.deleteByCreatedAtBefore(cutoff);
        log.info("清理了 {} 天前的审计日志", daysToKeep);
        return 1;
    }

    /**
     * 审计日志构建器
     */
    public static class AuditLogBuilder {
        private final AuditLog auditLog = new AuditLog();
        private final AuditLogService service;
        private final ObjectMapper objectMapper = new ObjectMapper();

        public AuditLogBuilder(AuditLogService service) {
            this.service = service;
        }

        public AuditLogBuilder workspaceId(UUID workspaceId) {
            auditLog.setWorkspaceId(workspaceId);
            return this;
        }

        public AuditLogBuilder userId(String userId) {
            auditLog.setUserId(userId);
            return this;
        }

        public AuditLogBuilder userName(String userName) {
            auditLog.setUserName(userName);
            return this;
        }

        public AuditLogBuilder action(String action) {
            auditLog.setAction(action);
            return this;
        }

        public AuditLogBuilder resourceType(String resourceType) {
            auditLog.setResourceType(resourceType);
            return this;
        }

        public AuditLogBuilder resourceId(UUID resourceId) {
            auditLog.setResourceId(resourceId);
            return this;
        }

        public AuditLogBuilder resourceName(String resourceName) {
            auditLog.setResourceName(resourceName);
            return this;
        }

        public AuditLogBuilder details(Object details) {
            try {
                auditLog.setDetails(objectMapper.writeValueAsString(details));
            } catch (Exception e) {
                auditLog.setDetails(String.valueOf(details));
            }
            return this;
        }

        public AuditLogBuilder oldValue(Object oldValue) {
            try {
                auditLog.setOldValue(objectMapper.writeValueAsString(oldValue));
            } catch (Exception e) {
                auditLog.setOldValue(String.valueOf(oldValue));
            }
            return this;
        }

        public AuditLogBuilder newValue(Object newValue) {
            try {
                auditLog.setNewValue(objectMapper.writeValueAsString(newValue));
            } catch (Exception e) {
                auditLog.setNewValue(String.valueOf(newValue));
            }
            return this;
        }

        public AuditLogBuilder result(String result) {
            auditLog.setResult(result);
            return this;
        }

        public AuditLogBuilder errorMessage(String errorMessage) {
            auditLog.setErrorMessage(errorMessage);
            return this;
        }

        public AuditLogBuilder clientIp(String clientIp) {
            auditLog.setClientIp(clientIp);
            return this;
        }

        public AuditLogBuilder userAgent(String userAgent) {
            auditLog.setUserAgent(userAgent);
            return this;
        }

        public AuditLogBuilder requestPath(String requestPath) {
            auditLog.setRequestPath(requestPath);
            return this;
        }

        public AuditLogBuilder requestMethod(String requestMethod) {
            auditLog.setRequestMethod(requestMethod);
            return this;
        }

        public AuditLogBuilder durationMs(Long durationMs) {
            auditLog.setDurationMs(durationMs);
            return this;
        }

        /**
         * 异步保存
         */
        public void logAsync() {
            service.logAsync(auditLog);
        }

        /**
         * 同步保存
         */
        public AuditLog log() {
            return service.log(auditLog);
        }
    }
}
