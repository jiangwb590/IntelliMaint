package com.llmops.common.web.context;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.ResultCode;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * 基于 ThreadLocal 保存当前请求上下文。
 */
public final class AppRequestContextHolder {

    private static final ThreadLocal<AppRequestContext> CONTEXT = new ThreadLocal<>();

    private AppRequestContextHolder() {
    }

    public static void setContext(AppRequestContext context) {
        CONTEXT.set(context);
    }

    public static AppRequestContext getContext() {
        return CONTEXT.get();
    }

    public static void clear() {
        CONTEXT.remove();
    }

    public static UUID getWorkspaceId() {
        AppRequestContext context = getContext();
        return context == null ? null : context.getWorkspaceId();
    }

    public static UUID requireWorkspaceId() {
        UUID workspaceId = getWorkspaceId();
        if (workspaceId == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "X-Workspace-Id is required");
        }
        return workspaceId;
    }

    public static String getUserId() {
        AppRequestContext context = getContext();
        return context == null ? null : context.getUserId();
    }

    public static String requireUserId() {
        String userId = getUserId();
        if (!StringUtils.hasText(userId)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "X-User-Id is required");
        }
        return userId;
    }

    public static String getUsername() {
        AppRequestContext context = getContext();
        return context == null ? null : context.getUsername();
    }

    public static String getRole() {
        AppRequestContext context = getContext();
        return context == null ? null : context.getRole();
    }

    /**
     * 检查当前用户是否拥有指定角色（或更高权限）
     * 权限层级：owner > admin > member
     */
    public static boolean hasRole(String requiredRole) {
        String currentRole = getRole();
        if (currentRole == null || requiredRole == null) {
            return false;
        }
        if (currentRole.equals(requiredRole)) {
            return true;
        }
        // owner 包含 admin 和 member 权限，admin 包含 member 权限
        int currentLevel = roleLevel(currentRole);
        int requiredLevel = roleLevel(requiredRole);
        return currentLevel <= requiredLevel;
    }

    private static int roleLevel(String role) {
        return switch (role) {
            case "owner" -> 0;
            case "admin" -> 1;
            case "member" -> 2;
            default -> 99;
        };
    }
}
