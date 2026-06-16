package com.llmops.integration.service;

import com.llmops.integration.dto.SignalAnalysisDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 信号分析服务
 * 提供FFT频谱、时域波形、包络分析功能
 * 当前为模拟数据生成，后续可接入真实DSP算法
 */
@Slf4j
@Service
public class SignalAnalysisService {

    private static final int DEFAULT_SAMPLE_COUNT = 1024;
    private static final double DEFAULT_SAMPLE_RATE = 10000.0; // 10kHz

    /**
     * 获取综合信号分析结果
     */
    public SignalAnalysisDTO.SignalAnalysisResult analyzeSignal(UUID equipmentId, String sensorCode) {
        SignalAnalysisDTO.TimeDomainData timeDomain = generateTimeDomain(sensorCode);
        SignalAnalysisDTO.FftSpectrumData fftSpectrum = generateFftSpectrum(sensorCode);
        SignalAnalysisDTO.EnvelopeData envelope = generateEnvelope(sensorCode);

        return SignalAnalysisDTO.SignalAnalysisResult.builder()
                .timeDomain(timeDomain)
                .fftSpectrum(fftSpectrum)
                .envelope(envelope)
                .diagnosisHint(generateDiagnosisHint(sensorCode))
                .build();
    }

    /**
     * 生成时域波形数据
     */
    private SignalAnalysisDTO.TimeDomainData generateTimeDomain(String sensorCode) {
        List<Double> timeAxis = new ArrayList<>();
        List<Double> amplitude = new ArrayList<>();
        double dt = 1.0 / DEFAULT_SAMPLE_RATE;

        // 模拟振动信号：基频 + 2x谐波 + 噪声
        double baseFreq = 25.0; // 25Hz 基频（约1500RPM）
        double amplitudeBase = 2.5;
        double amplitude2x = 0.8;
        double noiseLevel = 0.15;

        for (int i = 0; i < DEFAULT_SAMPLE_COUNT; i++) {
            double t = i * dt;
            timeAxis.add(t);
            double signal = amplitudeBase * Math.sin(2 * Math.PI * baseFreq * t)
                    + amplitude2x * Math.sin(2 * Math.PI * 2 * baseFreq * t)
                    + noiseLevel * (Math.random() - 0.5);
            amplitude.add(signal);
        }

        // 计算统计指标
        double sumSq = amplitude.stream().mapToDouble(v -> v * v).sum();
        double rms = Math.sqrt(sumSq / amplitude.size());
        double peak = amplitude.stream().mapToDouble(Math::abs).max().orElse(0);

        return SignalAnalysisDTO.TimeDomainData.builder()
                .sensorCode(sensorCode)
                .sensorName("振动传感器-" + sensorCode)
                .samplingRate(DEFAULT_SAMPLE_RATE)
                .timeAxis(timeAxis)
                .amplitude(amplitude)
                .rms(Math.round(rms * 1000.0) / 1000.0)
                .peak(Math.round(peak * 1000.0) / 1000.0)
                .crestFactor(Math.round((peak / rms) * 1000.0) / 1000.0)
                .kurtosis(Math.round((3.0 + Math.random() * 2.0) * 100.0) / 100.0)
                .build();
    }

    /**
     * 生成FFT频谱数据
     */
    private SignalAnalysisDTO.FftSpectrumData generateFftSpectrum(String sensorCode) {
        int n = DEFAULT_SAMPLE_COUNT / 2;
        double freqRes = DEFAULT_SAMPLE_RATE / DEFAULT_SAMPLE_COUNT;
        List<Double> frequencyAxis = new ArrayList<>();
        List<Double> magnitude = new ArrayList<>();
        List<Double> phase = new ArrayList<>();

        // 模拟频谱：1x=25Hz, 2x=50Hz, 3x=75Hz, 以及轴承外圈缺陷频率BPFO=89Hz
        double[] peakFreqs = {25.0, 50.0, 75.0, 89.0, 178.0};
        double[] peakMags = {2.5, 0.8, 0.3, 1.2, 0.6};

        for (int i = 0; i < n; i++) {
            double freq = i * freqRes;
            frequencyAxis.add(Math.round(freq * 100.0) / 100.0);

            double mag = 0.02 + 0.01 * Math.random(); // 底噪
            for (int j = 0; j < peakFreqs.length; j++) {
                double dist = Math.abs(freq - peakFreqs[j]);
                if (dist < 5.0) {
                    mag += peakMags[j] * Math.exp(-dist * dist / 2.0);
                }
            }
            magnitude.add(Math.round(mag * 1000.0) / 1000.0);
            phase.add(Math.round((Math.random() * 360) * 10.0) / 10.0);
        }

        // 主要峰值
        List<SignalAnalysisDTO.PeakInfo> peaks = new ArrayList<>();
        String[] labels = {"1x 转速频率", "2x 谐波", "3x 谐波", "BPFO 外圈缺陷", "2×BPFO"};
        for (int i = 0; i < peakFreqs.length; i++) {
            peaks.add(SignalAnalysisDTO.PeakInfo.builder()
                    .frequency(peakFreqs[i])
                    .magnitude(peakMags[i])
                    .label(labels[i])
                    .build());
        }

        return SignalAnalysisDTO.FftSpectrumData.builder()
                .sensorCode(sensorCode)
                .sensorName("振动传感器-" + sensorCode)
                .frequencyResolution(freqRes)
                .frequencyAxis(frequencyAxis)
                .magnitude(magnitude)
                .phase(phase)
                .dominantPeaks(peaks)
                .build();
    }

    /**
     * 生成包络分析数据
     */
    private SignalAnalysisDTO.EnvelopeData generateEnvelope(String sensorCode) {
        int n = DEFAULT_SAMPLE_COUNT / 4;
        double freqRes = (DEFAULT_SAMPLE_RATE / 4) / n;
        List<Double> frequencyAxis = new ArrayList<>();
        List<Double> envelopeSpectrum = new ArrayList<>();

        // 轴承缺陷特征频率
        double bpfi = 132.0;  // 内圈缺陷频率
        double bpfo = 89.0;   // 外圈缺陷频率
        double bsf = 58.0;    // 滚动体缺陷频率
        double ftf = 11.5;    // 保持架频率

        double[] defectFreqs = {bpfi, bpfo, bsf, ftf, bpfi * 2, bpfo * 2};

        for (int i = 0; i < n; i++) {
            double freq = i * freqRes;
            frequencyAxis.add(Math.round(freq * 100.0) / 100.0);

            double mag = 0.005 + 0.003 * Math.random();
            for (double df : defectFreqs) {
                double dist = Math.abs(freq - df);
                if (dist < 4.0) {
                    mag += 0.5 * Math.exp(-dist * dist / 3.0);
                }
            }
            envelopeSpectrum.add(Math.round(mag * 10000.0) / 10000.0);
        }

        List<SignalAnalysisDTO.PeakInfo> defectPeaks = List.of(
                SignalAnalysisDTO.PeakInfo.builder().frequency(bpfi).magnitude(0.45).label("BPFI 内圈缺陷").build(),
                SignalAnalysisDTO.PeakInfo.builder().frequency(bpfo).magnitude(0.38).label("BPFO 外圈缺陷").build(),
                SignalAnalysisDTO.PeakInfo.builder().frequency(bsf).magnitude(0.22).label("BSF 滚动体缺陷").build(),
                SignalAnalysisDTO.PeakInfo.builder().frequency(ftf).magnitude(0.12).label("FTF 保持架频率").build()
        );

        return SignalAnalysisDTO.EnvelopeData.builder()
                .sensorCode(sensorCode)
                .sensorName("振动传感器-" + sensorCode)
                .frequencyAxis(frequencyAxis)
                .envelopeSpectrum(envelopeSpectrum)
                .bearingDefectFreqs(defectPeaks)
                .build();
    }

    private String generateDiagnosisHint(String sensorCode) {
        return "频谱分析显示25Hz基频处存在明显峰值，2x谐波幅值约为基频的32%，" +
                "包络谱中BPFO(89Hz)处出现明显峰值，提示轴承外圈可能存在早期缺陷，" +
                "建议加强监测频率并安排振动趋势跟踪。";
    }
}
