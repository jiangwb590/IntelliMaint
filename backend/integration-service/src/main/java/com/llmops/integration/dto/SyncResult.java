package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 同步结果DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SyncResult {

    /**
     * 连接器ID
     */
    private String connectorId;

    /**
     * 连接器类型
     */
    private String connectorType;

    /**
     * 是否成功
     */
    private boolean success;

    /**
     * 同步记录数
     */
    private int recordCount;

    /**
     * 新增记录数
     */
    private int insertCount;

    /**
     * 更新记录数
     */
    private int updateCount;

    /**
     * 删除记录数
     */
    private int deleteCount;

    /**
     * 错误记录数
     */
    private int errorCount;

    /**
     * 同步耗时(毫秒)
     */
    private long durationMs;

    /**
     * 错误消息
     */
    private String errorMessage;

    /**
     * 同步时间
     */
    private LocalDateTime syncTime;

    /**
     * 同步详情
     */
    @Builder.Default
    private List<SyncDetail> details = new ArrayList<>();

    /**
     * 创建成功结果
     */
    public static SyncResult success(String connectorId, String connectorType, int recordCount) {
        return SyncResult.builder()
                .connectorId(connectorId)
                .connectorType(connectorType)
                .success(true)
                .recordCount(recordCount)
                .syncTime(LocalDateTime.now())
                .build();
    }

    /**
     * 创建失败结果
     */
    public static SyncResult failed(String connectorId, String connectorType, String errorMessage) {
        return SyncResult.builder()
                .connectorId(connectorId)
                .connectorType(connectorType)
                .success(false)
                .errorMessage(errorMessage)
                .syncTime(LocalDateTime.now())
                .build();
    }

    /**
     * 同步详情
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SyncDetail {
        /**
         * 记录ID
         */
        private String recordId;

        /**
         * 操作类型 (INSERT, UPDATE, DELETE, ERROR)
         */
        private String operation;

        /**
         * 数据类型
         */
        private String dataType;

        /**
         * 错误消息
         */
        private String error;
    }
}
