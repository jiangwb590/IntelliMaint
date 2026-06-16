package com.llmops.auth.controller;

import com.llmops.auth.dto.LoginRequest;
import com.llmops.auth.dto.LoginResponse;
import com.llmops.auth.dto.RegisterRequest;
import com.llmops.auth.dto.UserDTO;
import com.llmops.auth.service.AuthService;
import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

/**
 * 认证控制器
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "认证服务", description = "用户登录、注册、Token刷新等接口")
public class AuthController {

    private final AuthService authService;

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        log.warn("业务异常: code={}, message={}", e.getCode(), e.getMessage());
        if (e.getCode() == null) {
            return Result.error(ResultCode.ERROR.getCode(), e.getMessage());
        }
        return Result.error(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidationException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .findFirst()
                .orElse("参数校验失败");
        log.warn("参数校验失败: {}", message);
        return Result.error(ResultCode.PARAM_ERROR.getCode(), message);
    }

    /**
     * 用户登录
     */
    @PostMapping("/login")
    @Operation(summary = "用户登录", description = "使用用户名和密码登录")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }

    /**
     * 用户注册
     */
    @PostMapping("/register")
    @Operation(summary = "用户注册", description = "注册新用户账号")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest request) {
        try {
            return Result.success(authService.register(request));
        } catch (BusinessException e) {
            log.warn("注册业务异常: code={}, message={}", e.getCode(), e.getMessage());
            return Result.error(e.getCode() != null ? e.getCode() : ResultCode.ERROR.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("注册系统异常: ", e);
            return Result.error(ResultCode.SYSTEM_ERROR);
        }
    }

    /**
     * 获取当前用户信息
     */
    @GetMapping("/me")
    @Operation(summary = "获取当前用户信息", description = "获取登录用户的详细信息")
    public Result<UserDTO> getCurrentUser(@RequestHeader("X-User-Id") String userId) {
        return Result.success(authService.getCurrentUser(userId));
    }

    /**
     * 刷新Token
     */
    @PostMapping("/refresh")
    @Operation(summary = "刷新Token", description = "刷新访问令牌")
    public Result<LoginResponse> refreshToken(@RequestHeader("X-User-Id") String userId) {
        return Result.success(authService.refreshToken(userId));
    }
}
