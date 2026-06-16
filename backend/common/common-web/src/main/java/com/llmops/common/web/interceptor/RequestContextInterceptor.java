package com.llmops.common.web.interceptor;

import com.llmops.common.web.context.AppRequestContext;
import com.llmops.common.web.context.AppRequestContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;

/**
 * 从请求头中提取用户与工作区上下文，供控制器和服务层统一使用。
 */
public class RequestContextInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        AppRequestContextHolder.setContext(AppRequestContext.builder()
                .workspaceId(parseUuid(request.getHeader("X-Workspace-Id")))
                .userId(request.getHeader("X-User-Id"))
                .username(request.getHeader("X-Username"))
                .role(request.getHeader("X-User-Role"))
                .build());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AppRequestContextHolder.clear();
    }

    private UUID parseUuid(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
