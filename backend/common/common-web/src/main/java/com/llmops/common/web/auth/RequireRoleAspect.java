package com.llmops.common.web.auth;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * 角色校验切面
 * 处理 @RequireRole 注解，检查当前用户是否拥有所需角色。
 * 权限层级：owner > admin > member
 *
 * 当角色信息为空时（如请求未经过网关注入 X-User-Role 头），放行请求。
 * 角色校验仅在角色信息存在时生效，确保开发环境和内部调用不受影响。
 */
@Slf4j
@Aspect
@Component
public class RequireRoleAspect {

    @Before("@annotation(requireRole)")
    public void checkRole(JoinPoint joinPoint, RequireRole requireRole) {
        doCheckRole(joinPoint, requireRole);
    }

    @Before("@within(requireRole)")
    public void checkClassRole(JoinPoint joinPoint, RequireRole requireRole) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        if (method.getAnnotation(RequireRole.class) != null) {
            return;
        }
        doCheckRole(joinPoint, requireRole);
    }

    private void doCheckRole(JoinPoint joinPoint, RequireRole requireRole) {
        String requiredRole = requireRole.value();
        String currentRole = AppRequestContextHolder.getRole();

        // 角色信息为空时放行（请求未经过网关注入角色头，如开发环境/内部调用）
        if (currentRole == null) {
            log.debug("角色信息为空, 跳过角色校验, 需要角色={}, 方法={}",
                    requiredRole, getMethodName(joinPoint));
            return;
        }

        if (!AppRequestContextHolder.hasRole(requiredRole)) {
            log.warn("角色校验失败: 当前角色={}, 需要角色={}, 方法={}",
                    currentRole, requiredRole, getMethodName(joinPoint));
            throw new BusinessException(ResultCode.ACCESS_DENIED, requireRole.message());
        }

        log.debug("角色校验通过: 当前角色={}, 需要角色={}", currentRole, requiredRole);
    }

    private String getMethodName(JoinPoint joinPoint) {
        return joinPoint.getSignature().getDeclaringTypeName() + "." + joinPoint.getSignature().getName();
    }
}
