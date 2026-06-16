import React, { useEffect, useRef } from 'react';
import * as echarts from 'echarts';
import {
  DegradationTrajectory, DEGRADATION_PHASE_COLORS,
  EVENT_TYPE_COLORS
} from '@/services/degradationApi';
import styles from './TrajectoryChart.module.css';

interface TrajectoryChartProps {
  data: DegradationTrajectory | null;
  loading?: boolean;
}

const PHASE_RANGES: Array<{ phase: string; min: number; max: number; color: string }> = [
  { phase: 'FAULT', min: 0, max: 25, color: DEGRADATION_PHASE_COLORS.FAULT },
  { phase: 'SEVERE', min: 25, max: 48, color: DEGRADATION_PHASE_COLORS.SEVERE_DEGRADATION },
  { phase: 'MODERATE', min: 48, max: 68, color: DEGRADATION_PHASE_COLORS.MODERATE_DEGRADATION },
  { phase: 'MILD', min: 68, max: 85, color: DEGRADATION_PHASE_COLORS.MILD_DEGRADATION },
  { phase: 'NORMAL', min: 85, max: 100, color: DEGRADATION_PHASE_COLORS.NORMAL },
];

const TrajectoryChart: React.FC<TrajectoryChartProps> = ({ data, loading }) => {
  const chartRef = useRef<HTMLDivElement>(null);
  const instanceRef = useRef<echarts.ECharts | null>(null);

  useEffect(() => {
    if (!chartRef.current) return;
    if (!instanceRef.current) {
      instanceRef.current = echarts.init(chartRef.current);
    }
    const chart = instanceRef.current;

    if (!data || loading) {
      chart.showLoading('default', { text: '加载中...' });
      return;
    }
    chart.hideLoading();

    const snapshots = data.snapshots || [];
    const events = data.events || [];
    const transitions = data.phaseTransitions || [];

    const times = snapshots.map(s => s.time.slice(0, 16).replace('T', ' '));
    const healthScores = snapshots.map(s => s.healthScore);
    const faultProbs = snapshots.map(s => s.faultProbability);

    // 阶段色带 markArea：每个区域需要 [起点, 终点] 两个点
    const phaseAreas: Array<[{ yAxis: number; itemStyle: { color: string; opacity: number }; label: { show: boolean } }, { yAxis: number }]> = PHASE_RANGES.map(range => [
      { yAxis: range.min, itemStyle: { color: range.color, opacity: 0.06 }, label: { show: false } },
      { yAxis: range.max },
    ]) as any;

    // 事件标注 markPoints
    const alertMarks: any[] = [];
    events.forEach(evt => {
      const idx = times.findIndex(t => t.startsWith(evt.time.slice(0, 16)));
      if (idx >= 0 && healthScores[idx] != null) {
        alertMarks.push({
          coord: [idx, healthScores[idx]],
          value: evt.title?.slice(0, 6) || evt.type,
          itemStyle: { color: EVENT_TYPE_COLORS[evt.type] || '#8c8c8c' },
        });
      }
    });

    // 阶段转换 markLines
    const transitionLines: any[] = [];
    transitions.forEach(tr => {
      const idx = times.findIndex(t => t.startsWith(tr.transitionTime?.slice(0, 16)));
      if (idx >= 0) {
        transitionLines.push({
          xAxis: idx,
          label: {
            formatter: `${tr.fromPhase?.slice(0, 4)}→${tr.toPhase?.slice(0, 4)}`,
            fontSize: 10,
          },
          lineStyle: { color: '#722ed1', type: 'dashed', width: 1.5 },
        });
      }
    });

    const option: echarts.EChartsOption = {
      tooltip: { trigger: 'axis' },
      legend: {
        data: ['健康分数', '故障概率'],
        bottom: 30,
      },
      grid: { top: 30, bottom: 80, left: 60, right: 60 },
      xAxis: {
        type: 'category',
        data: times,
        axisLabel: {
          formatter: (v: string) => v.slice(5),
          fontSize: 10,
          rotate: 30,
        },
      },
      yAxis: [
        {
          type: 'value',
          name: '健康分数',
          min: 0,
          max: 100,
          axisLabel: { fontSize: 11 },
        },
        {
          type: 'value',
          name: '故障概率(%)',
          min: 0,
          max: 100,
          axisLabel: { fontSize: 11 },
        },
      ],
      dataZoom: [
        { type: 'slider', start: 0, end: 100, bottom: 0 },
        { type: 'inside' },
      ],
      series: [
        {
          name: '健康分数',
          type: 'line',
          data: healthScores,
          smooth: true,
          lineStyle: { width: 2.5, color: '#1890ff' },
          itemStyle: { color: '#1890ff' },
          areaStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: 'rgba(24,144,255,0.15)' },
              { offset: 1, color: 'rgba(24,144,255,0)' },
            ]),
          },
          markArea: { data: phaseAreas },
          markPoint: alertMarks.length > 0 ? {
            data: alertMarks,
            symbol: 'pin',
            symbolSize: 40,
            label: { fontSize: 9, color: '#fff' },
          } : undefined,
          markLine: transitionLines.length > 0 ? { data: transitionLines, symbol: 'none' } : undefined,
        },
        {
          name: '故障概率',
          type: 'line',
          yAxisIndex: 1,
          data: faultProbs,
          smooth: true,
          lineStyle: { width: 2, color: '#ff4d4f', type: 'dashed' },
          itemStyle: { color: '#ff4d4f' },
        },
      ],
    };

    chart.setOption(option, { replaceMerge: ['series'] });

    const handleResize = () => chart.resize();
    window.addEventListener('resize', handleResize);
    return () => { window.removeEventListener('resize', handleResize); };
  }, [data, loading]);

  useEffect(() => {
    return () => { instanceRef.current?.dispose(); instanceRef.current = null; };
  }, []);

  return (
    <div className={styles.container}>
      <div ref={chartRef} className={styles.chartWrapper} />
    </div>
  );
};

export default TrajectoryChart;
