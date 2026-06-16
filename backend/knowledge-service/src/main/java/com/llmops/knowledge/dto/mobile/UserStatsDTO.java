package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户统计 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserStatsDTO {
    private Integer totalHandled;        // 总处理工单数
    private Integer pendingCount;        // 待处理数
    private Integer completedToday;      // 今日完成数
    private Integer completedThisWeek;   // 本周完成数
    private Integer completedThisMonth;  // 本月完成数
    private Double avgResponseTime;      // 平均响应时间(小时)
    private Double satisfactionRate;     // 满意度评分
    private Integer ranking;             // 团队排名
}
