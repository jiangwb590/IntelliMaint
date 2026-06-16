import api from './api';

// ==================== 类型定义 ====================

export interface PeakInfo {
  frequency: number;
  magnitude: number;
  label: string;
}

export interface TimeDomainData {
  sensorCode: string;
  sensorName: string;
  samplingRate: number;
  timeAxis: number[];
  amplitude: number[];
  rms: number;
  peak: number;
  crestFactor: number;
  kurtosis: number;
}

export interface FftSpectrumData {
  sensorCode: string;
  sensorName: string;
  frequencyResolution: number;
  frequencyAxis: number[];
  magnitude: number[];
  phase: number[];
  dominantPeaks: PeakInfo[];
}

export interface EnvelopeData {
  sensorCode: string;
  sensorName: string;
  frequencyAxis: number[];
  envelopeSpectrum: number[];
  bearingDefectFreqs: PeakInfo[];
}

export interface SignalAnalysisResult {
  timeDomain: TimeDomainData;
  fftSpectrum: FftSpectrumData;
  envelope: EnvelopeData;
  diagnosisHint: string;
}

// ==================== API ====================

export const signalAnalysisApi = {
  /** 获取信号分析结果 */
  analyze: (equipmentId: string, sensorCode: string) =>
    api.get<SignalAnalysisResult>(`/signal-analysis/${equipmentId}/${sensorCode}`),
};
