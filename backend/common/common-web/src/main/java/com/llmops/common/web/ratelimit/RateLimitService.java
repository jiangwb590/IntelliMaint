package com.llmops.common.web.ratelimit;

import com.llmops.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 速率限制服务
 * 提供手动限流检查功能
 * 仅在 Redis 可用时生效
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(StringRedisTemplate.class)
public class RateLimitService {

    private final StringRedisTemplate redisTemplate;

    private static final String RATE_LIMIT_KEY_PREFIX = "rate_limit:";

    /**
     * 检查是否允许请求
     * @param key 限流键
     * @param window 时间窗口（秒）
     * @param maxRequests 最大请求数
     * @return 是否允许
     */
    public boolean allowRequest(String key, int window, int maxRequests) {
        String fullKey = RATE_LIMIT_KEY_PREFIX + key;
        
        Long currentCount = redisTemplate.opsForValue().increment(fullKey);
        
        if (currentCount != null && currentCount == 1) {
            redisTemplate.expire(fullKey, window, TimeUnit.SECONDS);
        }
        
        if (currentCount != null && currentCount > maxRequests) {
            log.warn("请求被限流: key={}, count={}, max={}", fullKey, currentCount, maxRequests);
            return false;
        }
        
        return true;
    }

    /**
     * 检查并抛出异常
     * @param key 限流键
     * @param window 时间窗口（秒）
     * @param maxRequests 最大请求数
     * @param message 错误消息
     * @throws BusinessException 超过限制时抛出
     */
    public void checkAndThrow(String key, int window, int maxRequests, String message) {
        if (!allowRequest(key, window, maxRequests)) {
            throw new BusinessException(message);
        }
    }

    /**
     * 检查并抛出异常（使用默认消息）
     */
    public void checkAndThrow(String key, int window, int maxRequests) {
        checkAndThrow(key, window, maxRequests, "请求过于频繁，请稍后再试");
    }

    /**
     * 获取当前计数
     */
    public long getCurrentCount(String key) {
        String fullKey = RATE_LIMIT_KEY_PREFIX + key;
        String count = redisTemplate.opsForValue().get(fullKey);
        return count != null ? Long.parseLong(count) : 0;
    }

    /**
     * 重置计数
     */
    public void reset(String key) {
        String fullKey = RATE_LIMIT_KEY_PREFIX + key;
        redisTemplate.delete(fullKey);
    }

    /**
     * 获取剩余配额
     */
    public long getRemainingQuota(String key, int maxRequests) {
        long current = getCurrentCount(key);
        return Math.max(0, maxRequests - current);
    }

    /**
     * 获取重置时间（秒）
     */
    public long getResetTime(String key) {
        String fullKey = RATE_LIMIT_KEY_PREFIX + key;
        Long ttl = redisTemplate.getExpire(fullKey, TimeUnit.SECONDS);
        return ttl != null && ttl > 0 ? ttl : 0;
    }
}
