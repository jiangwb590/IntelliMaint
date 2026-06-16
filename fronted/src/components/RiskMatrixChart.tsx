import React, { useEffect, useRef } from 'react';
import * as echarts from 'echarts';
import { RiskMatrixData, ALERT_LEVEL_LABELS } from '@/services/predictionApi';
import styles from './RiskMatrixChart.module.css';

interface RiskMatrixChartProps {
  data: RiskMatrixData | null;
  loading?: boolean;
}

const PROB_RANGES = ['0-20', '20-40', '40-60', '60-80', '80-100'];
const IMPACT_LABELS = ['可忽略', '轻微', '中等', '严重', '灾难'];

const RiskMatrixChart: React.FC<RiskMatrixChartProps> = ({ data, loading }) => {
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

    // Build 5x5 heatmap data
    const heatData: number[][] = [];
    const tooltipData: Record<string, { equipmentCount: number; alertCount: number }> = {};

    for (const cell of data.matrix) {
      const yIdx = PROB_RANGES.indexOf(cell.probabilityRange);
      const xIdx = cell.impact - 1;
      if (yIdx >= 0 && xIdx >= 0) {
        heatData.push([xIdx, yIdx, cell.equipmentCount]);
        tooltipData[`${xIdx}-${yIdx}`] = {
          equipmentCount: cell.equipmentCount,
          alertCount: cell.alertCount,
        };
      }
    }

    const option: echarts.EChartsOption = {
      tooltip: {
        formatter: (params: any) => {
          const key = `${params.data[0]}-${params.data[1]}`;
          const info = tooltipData[key];
          if (!info) return '';
          return `<div style="font-size:12px">
            <b>影响: ${IMPACT_LABELS[params.data[0]]}</b><br/>
            <b>概率: ${PROB_RANGES[params.data[1]]}%</b><br/>
            设备数: ${info.equipmentCount}<br/>
            告警数: ${info.alertCount}
          </div>`;
        },
      },
      grid: {
        top: 30,
        bottom: 60,
        left: 80,
        right: 40,
      },
      xAxis: {
        type: 'category',
        data: IMPACT_LABELS,
        name: '影响程度',
        nameLocation: 'middle',
        nameGap: 36,
        splitArea: { show: true },
        axisLabel: { fontSize: 11 },
      },
      yAxis: {
        type: 'category',
        data: PROB_RANGES.map(r => r + '%'),
        name: '发生概率',
        nameLocation: 'middle',
        nameGap: 56,
        splitArea: { show: true },
        axisLabel: { fontSize: 11 },
      },
      visualMap: {
        min: 0,
        max: 10,
        calculable: true,
        orient: 'horizontal',
        left: 'center',
        bottom: 0,
        inRange: {
          color: ['#e6f7ff', '#91d5ff', '#69c0ff', '#1890ff', '#096dd9', '#003a8c'],
        },
        text: ['高', '低'],
        show: false,
      },
      series: [
        {
          type: 'heatmap',
          data: heatData,
          label: {
            show: true,
            formatter: (params: any) => (params.data[2] > 0 ? params.data[2] : ''),
            fontSize: 14,
            fontWeight: 'bold',
          },
          emphasis: {
            itemStyle: {
              shadowBlur: 10,
              shadowColor: 'rgba(0, 0, 0, 0.5)',
            },
          },
          itemStyle: {
            borderColor: '#fff',
            borderWidth: 2,
            borderRadius: 4,
          },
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
    <div className={styles.riskMatrixContainer}>
      <div ref={chartRef} className={styles.chartWrapper} />
      <div className={styles.legend}>
        <div className={styles.legendItem}>
          <div className={styles.legendDot} style={{ background: '#91d5ff' }} />
          <span>低风险</span>
        </div>
        <div className={styles.legendItem}>
          <div className={styles.legendDot} style={{ background: '#1890ff' }} />
          <span>中风险</span>
        </div>
        <div className={styles.legendItem}>
          <div className={styles.legendDot} style={{ background: '#003a8c' }} />
          <span>高风险</span>
        </div>
      </div>
    </div>
  );
};

export default RiskMatrixChart;
