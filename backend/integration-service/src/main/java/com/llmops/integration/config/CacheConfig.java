package com.llmops.integration.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.SerializationException;

import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(30))
            .disableCachingNullValues()
            .serializeValuesWith(RedisSerializationContext.SerializationPair
                .fromSerializer(new GenericJackson2JsonRedisSerializer()));

        RedisCacheManager delegate = RedisCacheManager.builder(connectionFactory)
            .cacheDefaults(defaults)
            .build();

        return new FaultTolerantCacheManager(delegate, connectionFactory);
    }

    /**
     * Wraps RedisCacheManager to gracefully handle deserialization errors.
     * When old JDK-serialized data remains in Redis but the serializer has been changed to JSON,
     * the deserialization will fail. This wrapper catches such errors, treats them as cache misses,
     * and evicts the corrupted key so it gets regenerated.
     */
    @Slf4j
    static class FaultTolerantCacheManager implements CacheManager {

        private final RedisCacheManager delegate;
        private final RedisConnectionFactory connectionFactory;
        private final ConcurrentMap<String, Cache> cacheMap = new ConcurrentHashMap<>();

        FaultTolerantCacheManager(RedisCacheManager delegate, RedisConnectionFactory connectionFactory) {
            this.delegate = delegate;
            this.connectionFactory = connectionFactory;
        }

        @Override
        public Cache getCache(String name) {
            return cacheMap.computeIfAbsent(name, n -> {
                Cache original = delegate.getCache(n);
                return new FaultTolerantCache(original, connectionFactory);
            });
        }

        @Override
        public Collection<String> getCacheNames() {
            return delegate.getCacheNames();
        }
    }

    @Slf4j
    static class FaultTolerantCache implements Cache {

        private final Cache delegate;
        private final RedisConnectionFactory connectionFactory;

        FaultTolerantCache(Cache delegate, RedisConnectionFactory connectionFactory) {
            this.delegate = delegate;
            this.connectionFactory = connectionFactory;
        }

        @Override
        public String getName() {
            return delegate.getName();
        }

        @Override
        public Object getNativeCache() {
            return delegate.getNativeCache();
        }

        @Override
        public ValueWrapper get(Object key) {
            try {
                return delegate.get(key);
            } catch (SerializationException e) {
                log.warn("Cache deserialization failed for key '{}', evicting corrupted entry and treating as cache miss: {}",
                    key, e.getMessage());
                evict(key);
                return null;
            }
        }

        @Override
        public <T> T get(Object key, Class<T> type) {
            try {
                return delegate.get(key, type);
            } catch (SerializationException e) {
                log.warn("Cache deserialization failed for key '{}', evicting corrupted entry and treating as cache miss: {}",
                    key, e.getMessage());
                evict(key);
                return null;
            }
        }

        @Override
        public <T> T get(Object key, java.util.concurrent.Callable<T> valueLoader) {
            try {
                return delegate.get(key, valueLoader);
            } catch (SerializationException e) {
                log.warn("Cache deserialization failed for key '{}', evicting corrupted entry and treating as cache miss: {}",
                    key, e.getMessage());
                evict(key);
                return delegate.get(key, valueLoader);
            }
        }

        @Override
        public void put(Object key, Object value) {
            delegate.put(key, value);
        }

        @Override
        public void evict(Object key) {
            delegate.evict(key);
        }

        @Override
        public boolean evictIfPresent(Object key) {
            return delegate.evictIfPresent(key);
        }

        @Override
        public void clear() {
            delegate.clear();
        }

        @Override
        public boolean invalidate() {
            return delegate.invalidate();
        }
    }
}
