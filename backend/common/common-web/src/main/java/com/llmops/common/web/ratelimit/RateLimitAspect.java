package com.llmops.common.web.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

/**
 * 速率限制切面
 * 仅在 Redis 可用时生效
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
@ConditionalOnBean(StringRedisTemplate.class)
public class RateLimitAspect {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String RATE_LIMIT_KEY_PREFIX = "rate_limit:";
    private static final String HEADER_API_KEY = "X-API-Key";
    private static final String HEADER_USER_ID = "X-User-Id";

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint joinPoint, RateLimit rateLimit) throws Throwable {
        String key = buildKey(joinPoint, rateLimit);
        
        // 尝试获取限流计数
        Long currentCount = redisTemplate.opsForValue().increment(key);
        
        if (currentCount != null && currentCount == 1) {
            // 第一次访问，设置过期时间
            redisTemplate.expire(key, rateLimit.window(), TimeUnit.SECONDS);
        }
        
        // 检查是否超过限制
        if (currentCount != null && currentCount > rateLimit.maxRequests()) {
            log.warn("请求被限流: key={}, count={}, max={}", key, currentCount, rateLimit.maxRequests());
            throw new BusinessException(rateLimit.message());
        }
        
        log.debug("限流检查通过: key={}, count={}", key, currentCount);
        return joinPoint.proceed();
    }

    /**
     * 构建限流键
     */
    private String buildKey(ProceedingJoinPoint joinPoint, RateLimit rateLimit) {
        StringBuilder sb = new StringBuilder(RATE_LIMIT_KEY_PREFIX);
        
        // 添加自定义前缀
        if (!rateLimit.key().isEmpty()) {
            sb.append(rateLimit.key()).append(":");
        } else {
            // 默认使用类名+方法名
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            sb.append(method.getDeclaringClass().getSimpleName())
              .append(":")
              .append(method.getName())
              .append(":");
        }
        
        // 根据限流类型添加标识符
        String identifier = getIdentifier(rateLimit.type());
        sb.append(identifier);
        
        return sb.toString();
    }

    /**
     * 获取限流标识符
     */
    private String getIdentifier(RateLimit.LimitType type) {
        HttpServletRequest request = getRequest();
        
        switch (type) {
            case IP:
                return getClientIp(request);
            case USER:
                String userId = request.getHeader(HEADER_USER_ID);
                return userId != null ? userId : "anonymous";
            case API_KEY:
                String apiKey = request.getHeader(HEADER_API_KEY);
                return apiKey != null ? apiKey : "no-key";
            case GLOBAL:
            default:
                return "global";
        }
    }

    /**
     * 获取客户端IP
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 多个代理时取第一个IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip != null ? ip : "unknown";
    }

    /**
     * 获取当前请求
     */
    private HttpServletRequest getRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new IllegalStateException("无法获取当前请求上下文");
        }
        return attributes.getRequest();
    }
}
