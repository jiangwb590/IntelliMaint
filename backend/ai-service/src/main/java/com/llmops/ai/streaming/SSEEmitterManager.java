package com.llmops.ai.streaming;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SSE Emitter管理器
 */
@Slf4j
@Component
public class SSEEmitterManager {

    private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    /**
     * 创建Emitter
     */
    public SseEmitter createEmitter(String requestId) {
        SseEmitter emitter = new SseEmitter(600000L); // 10分钟超时

        emitter.onCompletion(() -> {
            log.debug("SSE连接完成: {}", requestId);
            emitters.remove(requestId);
        });

        emitter.onTimeout(() -> {
            log.warn("SSE连接超时: {}", requestId);
            emitters.remove(requestId);
        });

        emitter.onError((e) -> {
            log.error("SSE连接出错: {}", requestId, e);
            emitters.remove(requestId);
        });

        emitters.put(requestId, emitter);
        return emitter;
    }

    /**
     * 发送数据
     */
    public void send(String requestId, String data) {
        SseEmitter emitter = emitters.get(requestId);
        if (emitter != null) {
            try {
                emitter.send(SseEmitter.event()
                        .name("message")
                        .data(data));
            } catch (IOException e) {
                log.error("发送SSE消息失败: {}", requestId, e);
                removeEmitter(requestId);
            }
        }
    }

    /**
     * 发送完成事件
     */
    public void complete(String requestId) {
        SseEmitter emitter = emitters.remove(requestId);
        if (emitter != null) {
            try {
                emitter.send(SseEmitter.event()
                        .name("complete")
                        .data("done"));
                emitter.complete();
            } catch (IOException e) {
                log.error("完成SSE连接失败: {}", requestId, e);
            }
        }
    }

    /**
     * 发送错误事件
     */
    public void error(String requestId, String errorMessage) {
        SseEmitter emitter = emitters.remove(requestId);
        if (emitter != null) {
            try {
                emitter.send(SseEmitter.event()
                        .name("error")
                        .data(errorMessage));
                emitter.complete();
            } catch (IOException e) {
                log.error("发送SSE错误失败: {}", requestId, e);
            }
        }
    }

    /**
     * 移除Emitter
     */
    public void removeEmitter(String requestId) {
        SseEmitter emitter = emitters.remove(requestId);
        if (emitter != null) {
            emitter.complete();
        }
    }
}
