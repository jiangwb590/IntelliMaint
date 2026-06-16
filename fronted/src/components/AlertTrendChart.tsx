import React, { useEffect, useRef } from 'react';
import * as echarts from 'echarts';
import { AlertTrendPoint } from '@/services/predictionApi';
import styles from './AlertTrendChart.module.css';

interface AlertTrendChartProps {
  data: AlertTrendPoint[] | null;
  loading?: boolean;
}

const LEVEL_COLORS: Record<string, string> = {
  info: '#1890ff',
  warning: '#faad14',
  critical: '#ff4d4f',
  emergency: '#cf1322',
};

const AlertTrendChart: React.FC<AlertTrendChartProps> = ({ data, loading }) => {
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

    const dates = data.map(d => d.date);

    const option: echarts.EChartsOption = {
      tooltip: {
        trigger: 'axis',
        axisPointer: { type: 'cross' },
      },
      legend: {
        data: ['提示', '警告', '严重', '紧急'],
        bottom: 0,
      },
      grid: {
        top: 20,
        bottom: 40,
        left: 50,
        right: 20,
      },
      xAxis: {
        type: 'category',
        data: dates,
        boundaryGap: false,
        axisLabel: {
          formatter: (value: string) => value.slice(5),
          fontSize: 11,
        },
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
      },
      series: [
        {
          name: '提示',
          type: 'line',
          stack: 'total',
          areaStyle: { opacity: 0.3 },
          smooth: true,
          data: data.map(d => d.info),
          itemStyle: { color: LEVEL_COLORS.info },
        },
        {
          name: '警告',
          type: 'line',
          stack: 'total',
          areaStyle: { opacity: 0.3 },
          smooth: true,
          data: data.map(d => d.warning),
          itemStyle: { color: LEVEL_COLORS.warning },
        },
        {
          name: '严重',
          type: 'line',
          stack: 'total',
          areaStyle: { opacity: 0.3 },
          smooth: true,
          data: data.map(d => d.critical),
          itemStyle: { color: LEVEL_COLORS.critical },
        },
        {
          name: '紧急',
          type: 'line',
          stack: 'total',
          areaStyle: { opacity: 0.3 },
          smooth: true,
          data: data.map(d => d.emergency),
          itemStyle: { color: LEVEL_COLORS.emergency },
        },
      ],
    };

    chart.setOption(option, { replaceMerge: ['series'] });

    const handleResize = () => chart.resize();
    window.addEventListener('resize', handleResize);

    return () => {
      window.removeEventListener('resize', handleResize);
    };
  }, [data, loading]);

  useEffect(() => {
    return () => {
      instanceRef.current?.dispose();
      instanceRef.current = null;
    };
  }, []);

  return (
    <div className={styles.container}>
      <div ref={chartRef} className={styles.chartWrapper} />
    </div>
  );
};

export default AlertTrendChart;
