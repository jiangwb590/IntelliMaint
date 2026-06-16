package com.llmops.knowledge.adapter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 适配器统计信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdapterStatistics {

    /**
     * 接收/拉取的总数据条数
     */
    private Long totalDataCount;

    /**
     * 成功处理的数据条数
     */
    private Long successCount;

    /**
     * 处理失败的数据条数
     */
    private Long failureCount;

    /**
     * 最后接收数据时间
     */
    private LocalDateTime lastDataTime;

    /**
     * 总运行时间（秒）
     */
    private Long totalRunningSeconds;

    /**
     * 重启次数
     */
    private Integer restartCount;

    /**
     * 平均每秒处理数据量
     */
    private Double avgDataPerSecond;

    /**
     * 最后一批数据大小
     */
    private Integer lastBatchSize;

    /**
     * 错误率
     */
    public Double getErrorRate() {
        if (totalDataCount == null || totalDataCount == 0) {
            return 0.0;
        }
        return (failureCount != null ? failureCount : 0) * 100.0 / totalDataCount;
    }
}
