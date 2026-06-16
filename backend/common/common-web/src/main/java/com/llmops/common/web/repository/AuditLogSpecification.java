package com.llmops.common.web.repository;

import com.llmops.common.web.entity.AuditLog;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 审计日志动态查询条件构建器
 * 使用 Specification 动态拼接条件，避免 PostgreSQL 对 null 参数的类型推断错误
 */
public class AuditLogSpecification {

    public static Specification<AuditLog> search(
            UUID workspaceId, String userId, String action,
            String resourceType, String result,
            LocalDateTime startTime, LocalDateTime endTime) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (workspaceId != null) {
                predicates.add(cb.equal(root.get("workspaceId"), workspaceId));
            }
            if (userId != null && !userId.isEmpty()) {
                predicates.add(cb.equal(root.get("userId"), userId));
            }
            if (action != null && !action.isEmpty()) {
                predicates.add(cb.equal(root.get("action"), action));
            }
            if (resourceType != null && !resourceType.isEmpty()) {
                predicates.add(cb.equal(root.get("resourceType"), resourceType));
            }
            if (result != null && !result.isEmpty()) {
                predicates.add(cb.equal(root.get("result"), result));
            }
            if (startTime != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startTime));
            }
            if (endTime != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), endTime));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
