package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.simulator.HistoricalDataGenerator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 历史数据生成 API
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/simulator/history")
@RequiredArgsConstructor
@Tag(name = "Historical Data API", description = "历史数据生成接口")
public class HistoricalDataController {

    private final HistoricalDataGenerator historicalDataGenerator;

    /**
     * 生成历史数据
     */
    @PostMapping("/generate")
    @Operation(summary = "生成历史数据", description = "生成指定天数的历史设备数据")
    public Result<Map<String, Object>> generateHistory(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "10") int intervalMinutes) {
        
        log.info("[HistoricalDataController] Generating {} days of historical data", days);
        
        int records = historicalDataGenerator.generateHistoricalData(days, intervalMinutes);
        
        return Result.success(Map.of(
                "days", days,
                "intervalMinutes", intervalMinutes,
                "recordsGenerated", records,
                "message", "历史数据生成完成"
        ));
    }

    /**
     * 获取数据统计
     */
    @GetMapping("/stats")
    @Operation(summary = "数据统计", description = "获取当前数据库中的数据统计")
    public Result<Map<String, Object>> getStats() {
        return Result.success(historicalDataGenerator.getDataStatistics());
    }
}
