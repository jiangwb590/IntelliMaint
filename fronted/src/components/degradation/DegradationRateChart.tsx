import React, { useEffect, useRef } from 'react';
import * as echarts from 'echarts';
import { DegradationRateData } from '@/services/degradationApi';
import styles from './DegradationRateChart.module.css';

interface DegradationRateChartProps {
  data: DegradationRateData | null;
  loading?: boolean;
}

const DegradationRateChart: React.FC<DegradationRateChartProps> = ({ data, loading }) => {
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

    const history = data.rateHistory || [];
    const times = history.map(h => h.time.slice(0, 16).replace('T', ' '));
    const rates = history.map(h => h.rate);

    // 滑动平均 (3点窗口)
    const movingAvg: (number | null)[] = [];
    for (let i = 0; i < rates.length; i++) {
      const window = rates.slice(Math.max(0, i - 1), i + 2).filter(r => r != null) as number[];
      movingAvg.push(window.length > 0 ? window.reduce((a, b) => a + b, 0) / window.length : null);
    }

    const option: echarts.EChartsOption = {
      tooltip: { trigger: 'axis' },
      legend: { data: ['日退化量', '滑动平均'], bottom: 0 },
      grid: { top: 20, bottom: 40, left: 50, right: 20 },
      xAxis: {
        type: 'category',
        data: times,
        axisLabel: { formatter: (v: string) => v.slice(5), fontSize: 10, rotate: 30 },
      },
      yAxis: {
        type: 'value',
        name: '分数/天',
        axisLabel: { fontSize: 11 },
      },
      series: [
        {
          name: '日退化量',
          type: 'bar',
          data: rates.map(r => ({
            value: r,
            itemStyle: { color: r != null && r < 0 ? '#ef4444' : '#10b981' },
          })),
        },
        {
          name: '滑动平均',
          type: 'line',
          data: movingAvg,
          smooth: true,
          lineStyle: { width: 2, color: '#1890ff' },
          itemStyle: { color: '#1890ff' },
          markLine: {
            data: [{ yAxis: 0, lineStyle: { color: '#8c8c8c', type: 'solid', width: 1 } }],
            symbol: 'none',
            label: { formatter: '零线' },
          },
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

export default DegradationRateChart;
