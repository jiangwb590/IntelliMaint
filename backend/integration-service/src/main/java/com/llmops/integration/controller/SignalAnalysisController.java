package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.dto.SignalAnalysisDTO;
import com.llmops.integration.service.SignalAnalysisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * 信号分析控制器
 * 提供FFT频谱、时域波形、包络分析API
 */
@Slf4j
@RestController
@RequestMapping("/signal-analysis")
@RequiredArgsConstructor
@Tag(name = "信号分析", description = "FFT频谱/时域波形/包络分析API")
public class SignalAnalysisController {

    private final SignalAnalysisService signalAnalysisService;

    /**
     * 获取综合信号分析结果
     */
    @GetMapping("/{equipmentId}/{sensorCode}")
    @Operation(summary = "获取信号分析结果（时域+FFT+包络）")
    public Result<SignalAnalysisDTO.SignalAnalysisResult> analyzeSignal(
            @PathVariable UUID equipmentId,
            @PathVariable String sensorCode) {
        return Result.success(signalAnalysisService.analyzeSignal(equipmentId, sensorCode));
    }
}
