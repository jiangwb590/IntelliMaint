import React, { useState, useEffect } from 'react';
import { Select, Spin, message } from 'antd';
import ReactECharts from 'echarts-for-react';
import { signalAnalysisApi, SignalAnalysisResult, PeakInfo } from '../services/signalAnalysisApi';
import styles from './SignalAnalysisPanel.module.css';

interface Props {
  equipmentId: string;
  /** 可选的振动类传感器列表 */
  vibrationSensors?: { code: string; name: string }[];
}

/** 峰值标注线生成 */
function buildPeakMarkLines(peaks: Peak[]) {
  if (!peaks || peaks.length === 0) return {};
  return {
    markLine: {
      silent: true,
      symbol: 'none',
      lineStyle: { type: 'dashed', width: 1, opacity: 0.7 },
      data: peaks.map(p => ({
        xAxis: p.frequency,
        label: {
          formatter: p.label || `${p.frequency}Hz`,
          fontSize: 9,
          position: 'insideEndTop',
        },
        lineStyle: { color: p.color || '#ff4d4f' },
      })),
    },
  };
}

interface Peak {
  frequency: number;
  label: string;
  color?: string;
}

const SignalAnalysisPanel: React.FC<Props> = ({ equipmentId, vibrationSensors }) => {
  const [data, setData] = useState<SignalAnalysisResult | null>(null);
  const [loading, setLoading] = useState(false);
  const [selectedSensor, setSelectedSensor] = useState<string>('');

  // 默认传感器列表
  const sensors = vibrationSensors?.length
    ? vibrationSensors
    : [{ code: 'VIB-001', name: '主轴振动传感器' }];

  useEffect(() => {
    if (!selectedSensor && sensors.length > 0) {
      setSelectedSensor(sensors[0].code);
    }
  }, [sensors]);

  useEffect(() => {
    if (selectedSensor && equipmentId) {
      fetchAnalysis();
    }
  }, [selectedSensor, equipmentId]);

  const fetchAnalysis = async () => {
    setLoading(true);
    try {
      const res = await signalAnalysisApi.analyze(equipmentId, selectedSensor);
      setData(res as unknown as SignalAnalysisResult);
    } catch (err) {
      console.error('获取信号分析数据失败:', err);
      message.error('信号分析加载失败');
    } finally {
      setLoading(false);
    }
  };

  if (loading && !data) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', padding: 60 }}>
        <Spin size="large" tip="信号分析计算中..." />
      </div>
    );
  }

  // 时域波形图配置
  const timeDomainOption = data?.timeDomain ? {
    tooltip: { trigger: 'axis', formatter: (params: any) => `t: ${params[0]?.value?.toFixed(4)}s<br/>幅值: ${params[0]?.data?.toFixed(3)}` },
    grid: { left: 60, right: 20, top: 20, bottom: 40 },
    xAxis: {
      type: 'category',
      data: data.timeDomain.timeAxis.map(t => t.toFixed(4)),
      axisLabel: { fontSize: 9, interval: 127, formatter: (v: string) => `${(parseFloat(v) * 1000).toFixed(1)}ms` },
      name: '时间',
    },
    yAxis: { type: 'value', name: '幅值', axisLabel: { fontSize: 10 } },
    series: [{
      type: 'line',
      data: data.timeDomain.amplitude,
      smooth: false,
      symbol: 'none',
      lineStyle: { width: 1, color: '#667eea' },
      itemStyle: { color: '#667eea' },
    }],
    dataZoom: [
      { type: 'inside', start: 0, end: 10 },
    ],
  } : {};

  // FFT频谱图配置
  const fftOption = data?.fftSpectrum ? {
    tooltip: { trigger: 'axis', formatter: (params: any) => `频率: ${params[0]?.name}Hz<br/>幅值: ${params[0]?.data?.toFixed(4)}` },
    grid: { left: 60, right: 20, top: 30, bottom: 40 },
    xAxis: {
      type: 'category',
      data: data.fftSpectrum.frequencyAxis.map(f => f.toFixed(1)),
      axisLabel: { fontSize: 9, interval: 49, formatter: (v: string) => `${v}Hz` },
      name: '频率 (Hz)',
    },
    yAxis: { type: 'value', name: '幅值', axisLabel: { fontSize: 10 } },
    series: [{
      type: 'bar',
      data: data.fftSpectrum.magnitude,
      itemStyle: { color: '#6366f1' },
      barWidth: '60%',
      ...buildPeakMarkLines(
        (data.fftSpectrum.dominantPeaks || []).map(p => ({
          frequency: p.frequency,
          label: p.label,
          color: '#ff4d4f',
        }))
      ),
    }],
    dataZoom: [
      { type: 'inside', start: 0, end: 30 },
    ],
  } : {};

  // 包络分析图配置
  const envelopeOption = data?.envelope ? {
    tooltip: { trigger: 'axis', formatter: (params: any) => `频率: ${params[0]?.name}Hz<br/>包络幅值: ${params[0]?.data?.toFixed(5)}` },
    grid: { left: 60, right: 20, top: 30, bottom: 40 },
    xAxis: {
      type: 'category',
      data: data.envelope.frequencyAxis.map(f => f.toFixed(1)),
      axisLabel: { fontSize: 9, interval: 19, formatter: (v: string) => `${v}Hz` },
      name: '频率 (Hz)',
    },
    yAxis: { type: 'value', name: '包络幅值', axisLabel: { fontSize: 10 } },
    series: [{
      type: 'line',
      data: data.envelope.envelopeSpectrum,
      smooth: true,
      symbol: 'none',
      lineStyle: { width: 1.5, color: '#f59e0b' },
      areaStyle: { color: 'rgba(245,158,11,0.1)' },
      itemStyle: { color: '#f59e0b' },
      ...buildPeakMarkLines(
        (data.envelope.bearingDefectFreqs || []).map(p => ({
          frequency: p.frequency,
          label: p.label,
          color: '#ef4444',
        }))
      ),
    }],
    dataZoom: [
      { type: 'inside', start: 0, end: 50 },
    ],
  } : {};

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <span className={styles.title}>信号分析</span>
        <Select
          value={selectedSensor || undefined}
          onChange={setSelectedSensor}
          style={{ width: 200 }}
          size="small"
          options={sensors.map(s => ({ label: s.name, value: s.code }))}
        />
      </div>

      {data && (
        <>
          {/* 统计指标 */}
          <div className={styles.statsRow}>
            <div className={styles.statCard}>
              <div className={styles.statValue}>{data.timeDomain.rms?.toFixed(2)}</div>
              <div className={styles.statLabel}>RMS</div>
            </div>
            <div className={styles.statCard}>
              <div className={styles.statValue}>{data.timeDomain.peak?.toFixed(2)}</div>
              <div className={styles.statLabel}>峰值</div>
            </div>
            <div className={styles.statCard}>
              <div className={styles.statValue}>{data.timeDomain.crestFactor?.toFixed(2)}</div>
              <div className={styles.statLabel}>峰值因子</div>
            </div>
            <div className={styles.statCard}>
              <div className={styles.statValue}>{data.timeDomain.kurtosis?.toFixed(2)}</div>
              <div className={styles.statLabel}>峭度</div>
            </div>
          </div>

          {/* 时域波形 */}
          <div className={styles.chartCard}>
            <div className={styles.chartTitle}>时域波形</div>
            <ReactECharts option={timeDomainOption} style={{ height: 200 }} />
          </div>

          {/* FFT频谱 */}
          <div className={styles.chartCard}>
            <div className={styles.chartTitle}>FFT 频谱分析</div>
            <ReactECharts option={fftOption} style={{ height: 220 }} />
          </div>

          {/* 包络分析 */}
          <div className={styles.chartCard}>
            <div className={styles.chartTitle}>包络谱分析（轴承缺陷诊断）</div>
            <ReactECharts option={envelopeOption} style={{ height: 220 }} />
          </div>

          {/* AI诊断提示 */}
          {data.diagnosisHint && (
            <div className={styles.hintBox}>
              <div className={styles.hintLabel}>AI 诊断提示</div>
              {data.diagnosisHint}
            </div>
          )}
        </>
      )}
    </div>
  );
};

export default SignalAnalysisPanel;
