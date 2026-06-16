import React, { useRef, useEffect } from 'react';
import ReactECharts from 'echarts-for-react';
import { OeeGaugeData } from '@/services/oeeApi';
import styles from './OEEGaugeChart.module.css';

interface Props {
  data: OeeGaugeData | null;
  loading?: boolean;
}

const OEEGaugeChart: React.FC<Props> = ({ data, loading }) => {
  if (loading || !data) {
    return <div className={styles.container}>加载中...</div>;
  }

  const fmt = (v: number) => `${(v * 100).toFixed(1)}%`;

  const getGaugeColor = (value: number) => {
    if (value >= 0.85) return '#52c41a';
    if (value >= 0.60) return '#faad14';
    return '#ff4d4f';
  };

  const mainGaugeOption = {
    series: [{
      type: 'gauge',
      startAngle: 220,
      endAngle: -40,
      min: 0,
      max: 100,
      radius: '90%',
      splitNumber: 10,
      axisLine: {
        lineStyle: {
          width: 20,
          color: [[0.6, '#ff4d4f'], [0.85, '#faad14'], [1, '#52c41a']],
        },
      },
      pointer: { width: 5, length: '70%' },
      axisTick: { distance: -20, length: 6, lineStyle: { color: '#fff', width: 1 } },
      splitLine: { distance: -20, length: 20, lineStyle: { color: '#fff', width: 2 } },
      axisLabel: { distance: -30, color: '#999', fontSize: 11 },
      detail: {
        valueAnimation: true,
        formatter: (v: number) => `${v.toFixed(1)}%`,
        fontSize: 28,
        fontWeight: 'bold',
        offsetCenter: [0, '70%'],
        color: getGaugeColor(data.oeeRate),
      },
      title: { offsetCenter: [0, '90%'], fontSize: 14, color: '#999' },
      data: [{ value: data.oeeRate * 100, name: 'OEE' }],
    }],
  };

  const subGauges = [
    { label: '可用率', value: data.availabilityRate, key: 'avail' },
    { label: '性能率', value: data.performanceRate, key: 'perf' },
    { label: '良品率', value: data.qualityRate, key: 'qual' },
  ];

  return (
    <div className={styles.container}>
      <div className={styles.mainGauge}>
        <ReactECharts option={mainGaugeOption} style={{ height: 220 }} />
      </div>
      <div className={styles.subGauges}>
        {subGauges.map(g => (
          <div key={g.key} className={styles.subGauge}>
            <ReactECharts
              option={{
                series: [{
                  type: 'gauge',
                  startAngle: 220,
                  endAngle: -40,
                  min: 0,
                  max: 100,
                  radius: '95%',
                  axisLine: { lineStyle: { width: 12, color: [[g.value * 100, getGaugeColor(g.value)], [1, '#e8e8e8']] } },
                  pointer: { width: 3, length: '60%' },
                  axisTick: { show: false },
                  splitLine: { show: false },
                  axisLabel: { show: false },
                  detail: {
                    valueAnimation: true,
                    formatter: (v: number) => `${v.toFixed(1)}%`,
                    fontSize: 16,
                    fontWeight: 'bold',
                    offsetCenter: [0, '65%'],
                    color: getGaugeColor(g.value),
                  },
                  title: { offsetCenter: [0, '88%'], fontSize: 12, color: '#999' },
                  data: [{ value: g.value * 100, name: g.label }],
                }],
              }}
              style={{ height: 130 }}
            />
          </div>
        ))}
      </div>
    </div>
  );
};

export default OEEGaugeChart;
