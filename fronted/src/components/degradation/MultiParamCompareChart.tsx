import React, { useEffect, useRef, useState } from 'react';
import { Checkbox, Space } from 'antd';
import * as echarts from 'echarts';
import { ParamTrend, DegradationTrajectory } from '@/services/degradationApi';
import styles from './MultiParamCompareChart.module.css';

const SENSOR_OPTIONS = [
  { label: '振动', value: 'VIBRATION' },
  { label: '温度', value: 'TEMPERATURE' },
  { label: '压力', value: 'PRESSURE' },
  { label: '电流', value: 'CURRENT' },
];

const SENSOR_COLORS: Record<string, string> = {
  VIBRATION: '#f59e0b',
  TEMPERATURE: '#ef4444',
  PRESSURE: '#6366f1',
  CURRENT: '#8b5cf6',
  SPEED: '#06b6d4',
  FLOW: '#3b82f6',
};

interface MultiParamCompareChartProps {
  data: DegradationTrajectory | null;
  loading?: boolean;
}

const MultiParamCompareChart: React.FC<MultiParamCompareChartProps> = ({ data, loading }) => {
  const chartRef = useRef<HTMLDivElement>(null);
  const instanceRef = useRef<echarts.ECharts | null>(null);
  const [selectedTypes, setSelectedTypes] = useState<string[]>(['VIBRATION', 'TEMPERATURE']);
  const [normalized, setNormalized] = useState(true);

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

    const trends = (data.multiParamTrends || []).filter(t => selectedTypes.includes(t.sensorType));

    if (trends.length === 0) {
      chart.clear();
      chart.setOption({
        title: { text: '选择传感器类型查看退化对比', left: 'center', top: 'center', textStyle: { color: '#8c8c8c', fontSize: 14 } },
      });
      return;
    }

    // 归一化处理
    const normalizeValue = (val: number | null, min: number, max: number): number | null => {
      if (val == null) return null;
      if (max === min) return 50;
      return ((val - min) / (max - min)) * 100;
    };

    const series: any[] = [];
    const allTimesSet = new Set<string>();

    trends.forEach(trend => {
      const values = trend.dataPoints.map(d => d.value).filter((v): v is number => v != null);
      const min = Math.min(...values);
      const max = Math.max(...values);

      trend.dataPoints.forEach(dp => {
        allTimesSet.add(dp.time.slice(0, 16).replace('T', ' '));
      });

      const dataMap = new Map<string, number | null>();
      trend.dataPoints.forEach(dp => {
        const key = dp.time.slice(0, 16).replace('T', ' ');
        dataMap.set(key, normalized ? normalizeValue(dp.value, min, max) : dp.value);
      });

      series.push({
        name: trend.label + (normalized ? '(归一化)' : `(${trend.unit})`),
        type: 'line',
        smooth: true,
        data: Array.from(allTimesSet).map(t => dataMap.get(t) ?? null),
        lineStyle: { width: 2, color: SENSOR_COLORS[trend.sensorType] || '#8c8c8c' },
        itemStyle: { color: SENSOR_COLORS[trend.sensorType] || '#8c8c8c' },
      });
    });

    const allTimes = Array.from(allTimesSet).sort();

    const option: echarts.EChartsOption = {
      tooltip: { trigger: 'axis' },
      legend: { bottom: 0 },
      grid: { top: 20, bottom: 40, left: 50, right: 20 },
      xAxis: {
        type: 'category',
        data: allTimes,
        axisLabel: { formatter: (v: string) => v.slice(5), fontSize: 10, rotate: 30 },
      },
      yAxis: {
        type: 'value',
        name: normalized ? '归一化(%)' : '原始值',
        min: normalized ? 0 : undefined,
        max: normalized ? 100 : undefined,
      },
      series,
    };

    chart.setOption(option, { replaceMerge: ['series'] });
    const handleResize = () => chart.resize();
    window.addEventListener('resize', handleResize);
    return () => { window.removeEventListener('resize', handleResize); };
  }, [data, loading, selectedTypes, normalized]);

  useEffect(() => {
    return () => { instanceRef.current?.dispose(); instanceRef.current = null; };
  }, []);

  return (
    <div className={styles.container}>
      <div className={styles.controls}>
        <span style={{ fontSize: 13, color: '#8c8c8c' }}>传感器:</span>
        <Checkbox.Group
          options={SENSOR_OPTIONS}
          value={selectedTypes}
          onChange={v => setSelectedTypes(v as string[])}
        />
        <a
          style={{ fontSize: 13, marginLeft: 8 }}
          onClick={() => setNormalized(!normalized)}
        >
          {normalized ? '切换原始值' : '切换归一化'}
        </a>
      </div>
      <div ref={chartRef} className={styles.chartWrapper} />
    </div>
  );
};

export default MultiParamCompareChart;
