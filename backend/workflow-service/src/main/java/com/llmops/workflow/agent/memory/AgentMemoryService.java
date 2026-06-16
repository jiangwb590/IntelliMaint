package com.llmops.workflow.agent.memory;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Agent记忆服务
 * 管理短期上下文记忆
 */
@Slf4j
@Service
public class AgentMemoryService {

 private final RedisTemplate<String, Object> redisTemplate;

 // 内存存储作为Redis的降级方案
 private final Map<String, List<MemoryItem>> memoryStore = new ConcurrentHashMap<>();

 private static final String MEMORY_KEY_PREFIX = "agent:memory:";
 private static final long MEMORY_EXPIRE_HOURS =24;

 public AgentMemoryService() {
 this.redisTemplate = null;
 }

 @Autowired(required = false)
 public AgentMemoryService(RedisTemplate<String, Object> redisTemplate) {
 this.redisTemplate = redisTemplate;
 }

 /**
 * 添加记忆
 */
 public void addMemory(UUID sessionId, String role, String content) {
 String key = MEMORY_KEY_PREFIX + sessionId;
 MemoryItem item = new MemoryItem(role, content, System.currentTimeMillis());

 if (redisTemplate != null) {
 try {
 redisTemplate.opsForList().rightPush(key, item);
 redisTemplate.expire(key, MEMORY_EXPIRE_HOURS, TimeUnit.HOURS);

 // 保持最近20条记忆
 Long size = redisTemplate.opsForList().size(key);
 if (size != null && size >20) {
 redisTemplate.opsForList().leftPop(key);
 }
 return;
 } catch (Exception e) {
 log.warn("Redis not available, using in-memory storage");
 }
 }

 // 使用内存存储
 memoryStore.computeIfAbsent(key, k -> new ArrayList<>()).add(item);
 // 保持最近20条记忆
 List<MemoryItem> list = memoryStore.get(key);
 if (list.size() >20) {
 list.remove(0);
 }
 }

 /**
 * 获取记忆
 */
 public List<MemoryItem> getMemories(UUID sessionId) {
 String key = MEMORY_KEY_PREFIX + sessionId;

 if (redisTemplate != null) {
 try {
 List<Object> items = redisTemplate.opsForList().range(key,0, -1);

 List<MemoryItem> memories = new ArrayList<>();
 if (items != null) {
 for (Object item : items) {
 if (item instanceof MemoryItem) {
 memories.add((MemoryItem) item);
 } else if (item instanceof Map<?, ?> map) {
 String role = map.get("role") != null ? String.valueOf(map.get("role")) : "unknown";
 String content = map.get("content") != null ? String.valueOf(map.get("content")) : "";
 Long timestamp;
 Object ts = map.get("timestamp");
 if (ts instanceof Number n) {
 timestamp = n.longValue();
 } else if (ts != null) {
 try {
 timestamp = Long.parseLong(String.valueOf(ts));
 } catch (NumberFormatException ignored) {
 timestamp = System.currentTimeMillis();
 }
 } else {
 timestamp = System.currentTimeMillis();
 }
 memories.add(new MemoryItem(role, content, timestamp));
 }
 }
 }
 return memories;
 } catch (Exception e) {
 log.warn("Redis not available, using in-memory storage");
 }
 }

 // 使用内存存储
 return new ArrayList<>(memoryStore.getOrDefault(key, new ArrayList<>()));
 }

 /**
 * 获取格式化的记忆文本
 */
 public String getFormattedMemories(UUID sessionId) {
 List<MemoryItem> memories = getMemories(sessionId);
 StringBuilder sb = new StringBuilder();

 for (MemoryItem memory : memories) {
 sb.append(memory.getRole()).append(": ").append(memory.getContent()).append("\n");
 }

 return sb.toString();
 }

 /**
 * 清空记忆
 */
 public void clearMemory(UUID sessionId) {
 String key = MEMORY_KEY_PREFIX + sessionId;
 if (redisTemplate != null) {
 try {
 redisTemplate.delete(key);
 return;
 } catch (Exception e) {
 log.warn("Redis not available, using in-memory storage");
 }
 }
 // 使用内存存储
 memoryStore.remove(key);
 }

 /**
 *记忆项
 */
 public static class MemoryItem {
 private String role;
 private String content;
 private Long timestamp;

 public MemoryItem(String role, String content, Long timestamp) {
 this.role = role;
 this.content = content;
 this.timestamp = timestamp;
 }

 public String getRole() { return role; }
 public String getContent() { return content; }
 public Long getTimestamp() { return timestamp; }
 }
}
