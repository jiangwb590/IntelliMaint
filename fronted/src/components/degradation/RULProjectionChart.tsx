import React, { useEffect, useRef } from 'react';
import * as echarts from 'echarts';
import { RULProjection } from '@/services/degradationApi';
import styles from './RULProjectionChart.module.css';

interface RULProjectionChartProps {
  rulData: RULProjection | null;
  trajectoryData?: { snapshots: Array<{ time: string; healthScore: number | null }> } | null;
  loading?: boolean;
}

const RULProjectionChart: React.FC<RULProjectionChartProps> = ({ rulData, trajectoryData, loading }) => {
  const chartRef = useRef<HTMLDivElement>(null);
  const instanceRef = useRef<echarts.ECharts | null>(null);

  useEffect(() => {
    if (!chartRef.current) return;
    if (!instanceRef.current) {
      instanceRef.current = echarts.init(chartRef.current);
    }
    const chart = instanceRef.current;

    if (!rulData || loading) {
      chart.showLoading('default', { text: '加载中...' });
      return;
    }
    chart.hideLoading();

    const snapshots = trajectoryData?.snapshots || [];
    const currentScore = rulData.healthScore ?? 50;
    const rate = rulData.degradationRate ?? -1;

    // 构建历史数据
    const histTimes: string[] = [];
    const histScores: (number | null)[] = [];
    snapshots.forEach(s => {
      histTimes.push(s.time.slice(0, 10));
      histScores.push(s.healthScore);
    });

    // 构建预测投影
    const now = new Date();
    const projDays: string[] = [];
    const projUpper: (number | null)[] = [];
    const projLower: (number | null)[] = [];
    const projMain: (number | null)[] = [];

    if (rate < 0) {
      const daysToZero = Math.abs(currentScore / rate);
      const maxDays = Math.min(Math.ceil(daysToZero) + 7, 180);
      for (let d = 1; d <= maxDays; d++) {
        const date = new Date(now.getTime() + d * 86400000);
        projDays.push(date.toISOString().slice(0, 10));
        const projected = currentScore + rate * d;
        projMain.push(Math.max(0, projected));

        // 置信区间
        const uncertainty = Math.abs(rate) * 0.3 * Math.sqrt(d);
        projUpper.push(Math.min(100, Math.max(0, projected + uncertainty)));
        projLower.push(Math.max(0, projected - uncertainty));
      }
    }

    // 合并时间轴
    const allTimes = [...histTimes, ...projDays];
    const allHistScores = [...histScores, ...new Array(projDays.length).fill(null)];
    const allProjMain = [...new Array(histTimes.length).fill(null), ...projMain];
    const allProjUpper = [...new Array(histTimes.length).fill(null), ...projUpper];
    const allProjLower = [...new Array(histTimes.length).fill(null), ...projLower];

    const option: echarts.EChartsOption = {
      tooltip: { trigger: 'axis' },
      legend: { data: ['历史健康分数', '预测投影', '置信上界', '置信下界'], bottom: 0 },
      grid: { top: 20, bottom: 40, left: 50, right: 20 },
      xAxis: {
        type: 'category',
        data: allTimes,
        axisLabel: { formatter: (v: string) => v.slice(5), fontSize: 10, rotate: 30 },
      },
      yAxis: {
        type: 'value',
        name: '健康分数',
        min: 0,
        max: 100,
      },
      series: [
        {
          name: '历史健康分数',
          type: 'line',
          data: allHistScores,
          smooth: true,
          lineStyle: { width: 2.5, color: '#1890ff' },
          itemStyle: { color: '#1890ff' },
        },
        {
          name: '预测投影',
          type: 'line',
          data: allProjMain,
          smooth: true,
          lineStyle: { width: 2, color: '#ff4d4f', type: 'dashed' },
          itemStyle: { color: '#ff4d4f' },
        },
        {
          name: '置信上界',
          type: 'line',
          data: allProjUpper,
          smooth: true,
          lineStyle: { width: 1, color: 'transparent' },
          areaStyle: { color: 'rgba(255,77,79,0.12)' },
          symbol: 'none',
        },
        {
          name: '置信下界',
          type: 'line',
          data: allProjLower,
          smooth: true,
          lineStyle: { width: 1, color: 'transparent' },
          areaStyle: { color: 'rgba(255,77,79,0.12)' },
          symbol: 'none',
        },
      ],
    };

    chart.setOption(option, { replaceMerge: ['series'] });
    const handleResize = () => chart.resize();
    window.addEventListener('resize', handleResize);
    return () => { window.removeEventListener('resize', handleResize); };
  }, [rulData, trajectoryData, loading]);

  useEffect(() => {
    return () => { instanceRef.current?.dispose(); instanceRef.current = null; };
  }, []);

  return (
    <div className={styles.container}>
      <div ref={chartRef} className={styles.chartWrapper} />
    </div>
  );
};

export default RULProjectionChart;
