package com.llmops.knowledge.adapter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 适配器健康状态
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdapterHealthStatus {

    /**
     * 状态: UP, DOWN, UNKNOWN
     */
    private Status status;

    /**
     * 是否连接
     */
    private Boolean connected;

    /**
     * 最后成功时间
     */
    private LocalDateTime lastSuccessTime;

    /**
     * 最后失败时间
     */
    private LocalDateTime lastFailureTime;

    /**
     * 最后错误信息
     */
    private String lastErrorMessage;

    /**
     * 连续失败次数
     */
    private Integer consecutiveFailures;

    /**
     * 额外详情
     */
    private String details;

    public enum Status {
        UP,       // 健康
        DOWN,     // 不健康
        UNKNOWN   // 未知
    }

    public static AdapterHealthStatus healthy() {
        return AdapterHealthStatus.builder()
                .status(Status.UP)
                .connected(true)
                .lastSuccessTime(LocalDateTime.now())
                .consecutiveFailures(0)
                .build();
    }

    public static AdapterHealthStatus unhealthy(String errorMessage) {
        return AdapterHealthStatus.builder()
                .status(Status.DOWN)
                .connected(false)
                .lastFailureTime(LocalDateTime.now())
                .lastErrorMessage(errorMessage)
                .build();
    }

    public static AdapterHealthStatus unknown() {
        return AdapterHealthStatus.builder()
                .status(Status.UNKNOWN)
                .build();
    }
}
