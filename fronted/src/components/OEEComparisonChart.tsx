import React from 'react';
import ReactECharts from 'echarts-for-react';
import { EquipmentOeeComparison } from '@/services/oeeApi';
import styles from './OEEComparisonChart.module.css';

interface Props {
  equipmentList: EquipmentOeeComparison[];
  loading?: boolean;
}

const OEEComparisonChart: React.FC<Props> = ({ equipmentList, loading }) => {
  if (loading || !equipmentList?.length) {
    return <div className={styles.container}>加载中...</div>;
  }

  const names = equipmentList.map(e => e.equipmentName || e.equipmentCode || e.equipmentId.slice(0, 8));

  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params: any[]) => {
        let s = params[0]?.axisValue + '<br/>';
        let oee = 1;
        params.forEach((p: any) => {
          s += `${p.marker} ${p.seriesName}: ${p.value.toFixed(1)}%<br/>`;
          oee *= p.value / 100;
        });
        s += `<b>OEE: ${(oee * 100).toFixed(1)}%</b>`;
        return s;
      },
    },
    legend: { data: ['可用率', '性能率', '良品率'], bottom: 0 },
    grid: { left: 100, right: 30, top: 10, bottom: 40 },
    xAxis: {
      type: 'value',
      max: 100,
      axisLabel: { formatter: '{value}%' },
    },
    yAxis: { type: 'category', data: names, axisLabel: { fontSize: 11 } },
    series: [
      {
        name: '可用率',
        type: 'bar',
        stack: 'oee',
        data: equipmentList.map(e => +(e.availabilityRate * 100).toFixed(1)),
        itemStyle: { color: '#52c41a' },
        barWidth: 20,
      },
      {
        name: '性能率',
        type: 'bar',
        stack: 'oee',
        data: equipmentList.map(e => +(e.performanceRate * 100).toFixed(1)),
        itemStyle: { color: '#faad14' },
      },
      {
        name: '良品率',
        type: 'bar',
        stack: 'oee',
        data: equipmentList.map(e => +(e.qualityRate * 100).toFixed(1)),
        itemStyle: { color: '#1890ff' },
      },
    ],
  };

  return (
    <div className={styles.container}>
      <ReactECharts option={option} style={{ height: 250 }} />
    </div>
  );
};

export default OEEComparisonChart;
