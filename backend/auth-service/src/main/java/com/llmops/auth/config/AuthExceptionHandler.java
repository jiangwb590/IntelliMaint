package com.llmops.auth.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.annotation.PostConstruct;

/**
 * 认证服务异常处理器
 *
 * 注意：通用异常处理已由 common-web 的 GlobalExceptionHandler 统一负责，
 * 此处不再重复声明 @ExceptionHandler，避免两个 RestControllerAdvice
 * 同时处理同一异常类型导致 Spring MVC 处理器歧义。
 */
@Slf4j
@RestControllerAdvice
public class AuthExceptionHandler {

    @PostConstruct
    public void init() {
        log.info("AuthExceptionHandler 已加载（通用异常由 GlobalExceptionHandler 处理）");
    }
}
