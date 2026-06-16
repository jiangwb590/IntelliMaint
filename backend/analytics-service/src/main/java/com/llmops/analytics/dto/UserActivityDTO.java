package com.llmops.analytics.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 用户活动统计DTO
 */
@Data
@Builder
public class UserActivityDTO {

    /** 新用户数 */
    private Long newUsers;

    /** 活跃用户数 */
    private Long activeUsers;

    /** 留存率(百分比) */
    private Double retentionRate;

    /** 周活跃用户 */
    private Long weeklyActiveUsers;

    /** 月活跃用户 */
    private Long monthlyActiveUsers;

    /** 用户平均会话时长(分钟) */
    private Double avgSessionDurationMinutes;

    /** 用户平均消息数 */
    private Double avgMessagesPerUser;
}