import React, { useMemo } from 'react';
import ReactECharts from 'echarts-for-react';
import { FtaNodeData } from '../services/rcaApi';
import styles from './FtaTreeChart.module.css';

interface Props {
  data: FtaNodeData | null | undefined;
  onNodeClick?: (node: FtaNodeData) => void;
}

/** 将 FtaNodeData 递归转换为 ECharts tree 数据 */
function toEchartsNode(node: FtaNodeData): any {
  const gateSymbol: Record<string, string> = {
    AND_GATE: 'rect',
    OR_GATE: 'diamond',
    EVENT: 'circle',
  };

  const eventColors: Record<string, string> = {
    TOP_EVENT: '#ff4d4f',
    INTERMEDIATE: '#faad14',
    BASIC_EVENT: '#52c41a',
    UNDEVELOPED: '#d9d9d9',
    EXTERNAL: '#1890ff',
  };

  const color = eventColors[node.eventType || ''] || '#666';
  const confirmedMark = node.isConfirmed ? ' [已确认]' : '';
  const probStr = node.probability != null ? ` (${(node.probability * 100).toFixed(1)}%)` : '';

  const result: any = {
    name: node.description + confirmedMark + probStr,
    symbol: gateSymbol[node.nodeType] || 'circle',
    symbolSize: node.nodeType !== 'EVENT' ? 28 : 20,
    itemStyle: {
      color: node.nodeType !== 'EVENT' ? '#8c8c8c' : color,
      borderColor: color,
      borderWidth: 2,
    },
    label: {
      fontSize: 11,
      color: '#333',
      width: 140,
      overflow: 'truncate',
    },
    rawData: node,
  };

  if (node.children && node.children.length > 0) {
    result.children = node.children.map(c => toEchartsNode(c));
  }

  return result;
}

const FtaTreeChart: React.FC<Props> = ({ data, onNodeClick }) => {
  const echartsData = useMemo(() => {
    if (!data) return null;
    return toEchartsNode(data);
  }, [data]);

  const option = useMemo(() => {
    if (!echartsData) return {};

    return {
      tooltip: {
        trigger: 'item',
        formatter: (params: any) => {
          const raw = params.data?.rawData as FtaNodeData | undefined;
          if (!raw) return params.name;
          let s = `<b>${raw.nodeType}</b>`;
          if (raw.eventType) s += ` (${raw.eventType})`;
          s += `<br/>${raw.description}`;
          if (raw.probability != null) s += `<br/>概率: ${(raw.probability * 100).toFixed(1)}%`;
          if (raw.isConfirmed) s += '<br/><span style="color:#52c41a">已确认</span>';
          if (raw.evidence) s += `<br/>证据: ${raw.evidence}`;
          return s;
        },
      },
      series: [{
        type: 'tree',
        data: [echartsData],
        top: '5%',
        left: '15%',
        bottom: '5%',
        right: '15%',
        symbolSize: 16,
        orient: 'TB' as const,
        label: {
          position: 'bottom' as const,
          verticalAlign: 'middle' as const,
          align: 'center' as const,
          fontSize: 11,
        },
        leaves: {
          label: {
            position: 'bottom' as const,
            verticalAlign: 'middle' as const,
          },
        },
        lineStyle: {
          color: '#999',
          width: 1.5,
          curveness: 0.5,
        },
        expandAndCollapse: false,
        animationDuration: 550,
        animationDurationUpdate: 750,
      }],
    };
  }, [echartsData]);

  if (!data) {
    return <div className={styles.emptyHint}>暂无FTA故障树数据，请先创建分析</div>;
  }

  const handleClick = (params: any) => {
    if (onNodeClick && params.data?.rawData) {
      onNodeClick(params.data.rawData as FtaNodeData);
    }
  };

  return (
    <div className={styles.container}>
      <ReactECharts
        option={option}
        style={{ height: 400 }}
        onEvents={{ click: handleClick }}
      />
    </div>
  );
};

export default FtaTreeChart;
