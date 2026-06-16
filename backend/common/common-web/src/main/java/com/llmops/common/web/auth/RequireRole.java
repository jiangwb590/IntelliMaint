package com.llmops.common.web.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 角色校验注解
 * 标注在 Controller 方法或类上，要求当前用户拥有指定角色才能访问。
 * 权限层级：owner > admin > member，高权限自动包含低权限。
 *
 * 用法示例：
 * - @RequireRole("admin")   — 仅 owner 和 admin 可访问
 * - @RequireRole("member")  — 所有成员可访问（默认级别）
 * - @RequireRole("owner")   — 仅 owner 可访问
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    /**
     * 所需最低角色，默认 member
     */
    String value() default "member";

    /**
     * 角色不足时的错误提示
     */
    String message() default "权限不足，无法访问该资源";
}
