import React from 'react';
import ReactECharts from 'echarts-for-react';
import { OeeTrendPoint } from '@/services/oeeApi';
import styles from './OEETrendChart.module.css';

interface Props {
  data: OeeTrendPoint[];
  loading?: boolean;
}

const OEETrendChart: React.FC<Props> = ({ data, loading }) => {
  if (loading) {
    return <div className={styles.container}>加载中...</div>;
  }

  const dates = data.map(d => d.date);
  const pct = (v: number) => +(v * 100).toFixed(1);

  const option = {
    tooltip: {
      trigger: 'axis',
      formatter: (params: any[]) => {
        let s = params[0]?.axisValue + '<br/>';
        params.forEach((p: any) => {
          s += `${p.marker} ${p.seriesName}: ${p.value.toFixed(1)}%<br/>`;
        });
        return s;
      },
    },
    legend: { data: ['OEE', '可用率', '性能率', '良品率'], bottom: 0 },
    grid: { left: 50, right: 20, top: 20, bottom: 40 },
    xAxis: { type: 'category', data: dates, axisLabel: { fontSize: 10 } },
    yAxis: {
      type: 'value',
      min: 0,
      max: 100,
      axisLabel: { formatter: '{value}%' },
    },
    series: [
      {
        name: 'OEE',
        type: 'line',
        data: data.map(d => pct(d.oeeRate)),
        smooth: true,
        lineStyle: { width: 3 },
        itemStyle: { color: '#667eea' },
        areaStyle: { color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: 'rgba(102,126,234,0.3)' }, { offset: 1, color: 'rgba(102,126,234,0.02)' }] } },
      },
      {
        name: '可用率',
        type: 'line',
        data: data.map(d => pct(d.availabilityRate)),
        smooth: true,
        lineStyle: { type: 'dashed' },
        itemStyle: { color: '#52c41a' },
      },
      {
        name: '性能率',
        type: 'line',
        data: data.map(d => pct(d.performanceRate)),
        smooth: true,
        lineStyle: { type: 'dashed' },
        itemStyle: { color: '#faad14' },
      },
      {
        name: '良品率',
        type: 'line',
        data: data.map(d => pct(d.qualityRate)),
        smooth: true,
        lineStyle: { type: 'dashed' },
        itemStyle: { color: '#1890ff' },
      },
    ],
  };

  return (
    <div className={styles.container}>
      <ReactECharts option={option} style={{ height: 280 }} />
    </div>
  );
};

export default OEETrendChart;
