package com.llmops.integration.scheduling;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

/**
 * 时间窗口
 * 
 * 表示允许执行维护工作的时间段
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimeWindow {

    /**
     * 开始时间
     */
    private LocalTime startTime;

    /**
     * 结束时间
     */
    private LocalTime endTime;

    /**
     * 适用的星期几（null表示每天）
     */
    private List<DayOfWeek> applicableDays;

    /**
     * 是否是维护窗口
     */
    private boolean isMaintenanceWindow;

    /**
     * 窗口描述
     */
    private String description;

    /**
     * 创建工作日维护窗口 (8:00-17:00)
     */
    public static TimeWindow workdayWindow() {
        return TimeWindow.builder()
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(17, 0))
                .applicableDays(List.of(
                        DayOfWeek.MONDAY,
                        DayOfWeek.TUESDAY,
                        DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY
                ))
                .isMaintenanceWindow(true)
                .description("工作日维护窗口")
                .build();
    }

    /**
     * 创建夜班维护窗口 (22:00-06:00)
     */
    public static TimeWindow nightShiftWindow() {
        return TimeWindow.builder()
                .startTime(LocalTime.of(22, 0))
                .endTime(LocalTime.of(6, 0))
                .applicableDays(List.of(
                        DayOfWeek.MONDAY,
                        DayOfWeek.TUESDAY,
                        DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY
                ))
                .isMaintenanceWindow(true)
                .description("夜班维护窗口")
                .build();
    }

    /**
     * 创建周末维护窗口 (全天)
     */
    public static TimeWindow weekendWindow() {
        return TimeWindow.builder()
                .startTime(LocalTime.of(0, 0))
                .endTime(LocalTime.of(23, 59))
                .applicableDays(List.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY))
                .isMaintenanceWindow(true)
                .description("周末维护窗口")
                .build();
    }

    /**
     * 检查指定时间是否在此窗口内
     */
    public boolean isApplicableAt(java.time.LocalDateTime dateTime) {
        // 检查星期几
        if (applicableDays != null && !applicableDays.isEmpty()) {
            if (!applicableDays.contains(dateTime.getDayOfWeek())) {
                return false;
            }
        }
        
        // 检查时间
        LocalTime time = dateTime.toLocalTime();
        
        // 处理跨午夜的情况（如夜班 22:00-06:00）
        if (startTime.isAfter(endTime)) {
            return time.isAfter(startTime) || time.isBefore(endTime);
        } else {
            return !time.isBefore(startTime) && !time.isAfter(endTime);
        }
    }
}
