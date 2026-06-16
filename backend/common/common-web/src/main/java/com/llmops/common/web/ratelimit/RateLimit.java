package com.llmops.common.web.ratelimit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 速率限制注解
 * 可用于方法或类级别
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {
    
    /**
     * 限制键前缀，用于区分不同的限流场景
     */
    String key() default "";
    
    /**
     * 时间窗口大小（秒）
     */
    int window() default 60;
    
    /**
     * 窗口内最大请求数
     */
    int maxRequests() default 100;
    
    /**
     * 限流类型：IP、USER、GLOBAL
     */
    LimitType type() default LimitType.IP;
    
    /**
     * 超过限制时的错误消息
     */
    String message() default "请求过于频繁，请稍后再试";
    
    enum LimitType {
        /**
         * 基于IP限流
         */
        IP,
        /**
         * 基于用户ID限流
         */
        USER,
        /**
         * 全局限流
         */
        GLOBAL,
        /**
         * 基于API Key限流
         */
        API_KEY
    }
}
