package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 信号分析相关DTO
 */
public class SignalAnalysisDTO {

    /**
     * 时域波形数据
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TimeDomainData {
        private String sensorCode;
        private String sensorName;
        private Double samplingRate;    // 采样率 Hz
        private List<Double> timeAxis;  // 时间轴 (秒)
        private List<Double> amplitude; // 幅值
        private Double rms;             // 均方根值
        private Double peak;            // 峰值
        private Double crestFactor;     // 峰值因子
        private Double kurtosis;        // 峭度
    }

    /**
     * FFT频谱数据
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FftSpectrumData {
        private String sensorCode;
        private String sensorName;
        private Double frequencyResolution; // 频率分辨率 Hz
        private List<Double> frequencyAxis; // 频率轴 (Hz)
        private List<Double> magnitude;     // 幅值谱
        private List<Double> phase;         // 相位谱
        private List<PeakInfo> dominantPeaks; // 主要峰值
    }

    /**
     * 包络分析数据
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EnvelopeData {
        private String sensorCode;
        private String sensorName;
        private List<Double> frequencyAxis;      // 频率轴 (Hz)
        private List<Double> envelopeSpectrum;   // 包络谱幅值
        private List<PeakInfo> bearingDefectFreqs; // 轴承缺陷频率特征
    }

    /**
     * 峰值信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PeakInfo {
        private Double frequency;  // 频率 Hz
        private Double magnitude;  // 幅值
        private String label;      // 标注（如：1x转速频率、BPFO等）
    }

    /**
     * 综合信号分析结果
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SignalAnalysisResult {
        private TimeDomainData timeDomain;
        private FftSpectrumData fftSpectrum;
        private EnvelopeData envelope;
        private String diagnosisHint; // AI诊断提示
    }
}
