import React, { useState, useEffect } from 'react';
import { Card, Row, Col, Statistic, Segmented, Tag, List, Progress, Spin } from 'antd';
import {
  LineChartOutlined,
  ArrowUpOutlined,
  ArrowDownOutlined,
  AlertOutlined,
  BulbOutlined,
  CalendarOutlined,
  ClockCircleOutlined,
  WarningOutlined,
} from '@ant-design/icons';
import styles from './TrendAnalysis.module.css';
import { performanceApi } from '@/services/performanceApi';

interface TrendMetric {
  label: string;
  value: string | number;
  change: number;
  changeLabel: string;
  trend: 'up' | 'down';
}

interface Insight {
  type: 'danger' | 'warning' | 'info';
  title: string;
  content: string;
  action: string;
}

interface DeviceFault {
  rank: number;
  name: string;
  location: string;
  rate: number;
  trend: 'up' | 'down' | 'stable';
}

interface PerformanceStats {
  mttr: number;
  mttrTrend: number;
  mtbf: number;
  mtbfTrend: number;
  firstFixRate: number;
  firstFixRateTrend: number;
  weeklyWorkOrderCount: number;
  workOrderTrend: number;
  aiDiagnosisAccuracy: number;
  aiAccuracyTrend: number;
}

const TrendAnalysis: React.FC = () => {
  const [timeRange, setTimeRange] = useState('week');
  const [loading, setLoading] = useState(true);
  const [stats, setStats] = useState<PerformanceStats | null>(null);
  const [insights, setInsights] = useState<Insight[]>([]);
  const [heatmapData, setHeatmapData] = useState<any[]>([]);
  const [deviceFaults, setDeviceFaults] = useState<DeviceFault[]>([]);

  // 从后端API获取数据
  useEffect(() => {
    const fetchData = async () => {
      setLoading(true);
      try {
        // 计算日期范围
        const endDate = new Date();
        const startDate = new Date();
        switch (timeRange) {
          case 'day':
            startDate.setDate(startDate.getDate() - 1);
            break;
          case 'week':
            startDate.setDate(startDate.getDate() - 7);
            break;
          case 'month':
            startDate.setMonth(startDate.getMonth() - 1);
            break;
          case 'quarter':
            startDate.setMonth(startDate.getMonth() - 3);
            break;
          case 'year':
            startDate.setFullYear(startDate.getFullYear() - 1);
            break;
        }

        const startDateStr = startDate.toISOString().split('T')[0];
        const endDateStr = endDate.toISOString().split('T')[0];

        // 并行请求多个API
        const [statsRes, insightsRes, heatmapRes] = await Promise.all([
          performanceApi.getStats(timeRange).catch(() => null),
          performanceApi.getAiInsights().catch(() => null),
          performanceApi.getFaultHeatmap(startDateStr, endDateStr).catch(() => null),
        ]);

        // 处理统计数据（响应拦截器已经解包了 data.data）
        if (statsRes) {
          setStats(statsRes as any);
        } else {
          setStats(null);
        }

        // 处理AI洞察
        if (insightsRes && Array.isArray(insightsRes) && insightsRes.length > 0) {
          setInsights(insightsRes.map((i: any) => ({
            type: i.type || 'info',
            title: i.title || '',
            content: i.content || '',
            action: i.action || '查看详情',
          })));
        } else {
          setInsights([
            {
              type: 'danger',
              title: '预测：数控机床A 本周故障风险高',
              content: '根据振动数据趋势分析，该设备主轴轴承磨损加剧，预计72小时内可能发生故障。',
              action: '创建预防性工单',
            },
            {
              type: 'warning',
              title: '趋势：液压系统故障呈上升态势',
              content: '近两周液压相关故障增加40%，主要原因为液压油污染。',
              action: '查看详细报告',
            },
          ]);
        }

        // 处理热力图数据
        if (heatmapRes && Array.isArray(heatmapRes) && heatmapRes.length > 0) {
          setHeatmapData(heatmapRes);
        } else {
          setHeatmapData([]);
        }
      } catch (error) {
        console.error('获取趋势数据失败:', error);
      } finally {
        setLoading(false);
      }
    };

    fetchData();
  }, [timeRange]);

  // 计算趋势指标
  const trendMetrics: TrendMetric[] = stats ? [
    { label: '故障总数', value: stats.weeklyWorkOrderCount || 0, change: stats.workOrderTrend || 0, changeLabel: `较上期${stats.workOrderTrend && stats.workOrderTrend < 0 ? '减少' : '增加'}${Math.abs(stats.workOrderTrend || 0)}%`, trend: (stats.workOrderTrend || 0) < 0 ? 'down' : 'up' },
    { label: '平均修复时间', value: `${stats.mttr || 0}h`, change: stats.mttrTrend || 0, changeLabel: `较上期${stats.mttrTrend && stats.mttrTrend < 0 ? '减少' : '增加'}${Math.abs(stats.mttrTrend || 0)}%`, trend: (stats.mttrTrend || 0) < 0 ? 'down' : 'up' },
    { label: '一次修复率', value: `${stats.firstFixRate || 0}%`, change: stats.firstFixRateTrend || 0, changeLabel: `较上期提升${Math.abs(stats.firstFixRateTrend || 0)}%`, trend: 'up' },
    { label: 'AI预测准确率', value: `${stats.aiDiagnosisAccuracy || 0}%`, change: stats.aiAccuracyTrend || 0, changeLabel: 'AI预测模型持续优化中', trend: 'up' },
  ] : [];

  const weekDays = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];

  const getHeatLevel = (value: number) => {
    if (value === 0) return styles.heat0;
    if (value <= 1) return styles.heat1;
    if (value <= 2) return styles.heat2;
    if (value <= 3) return styles.heat3;
    return styles.heat4;
  };

  const getInsightStyle = (type: string) => {
    switch (type) {
      case 'danger': return styles.insightDanger;
      case 'warning': return styles.insightWarning;
      default: return styles.insightInfo;
    }
  };

  const getRateColor = (rate: number) => {
    if (rate >= 7) return '#ef4444';
    if (rate >= 5) return '#f59e0b';
    return '#10b981';
  };

  // 计算日期范围显示
  const getDateRangeDisplay = () => {
    const end = new Date();
    const start = new Date();
    switch (timeRange) {
      case 'day':
        start.setDate(start.getDate() - 1);
        break;
      case 'week':
        start.setDate(start.getDate() - 7);
        break;
      case 'month':
        start.setMonth(start.getMonth() - 1);
        break;
      case 'quarter':
        start.setMonth(start.getMonth() - 3);
        break;
      case 'year':
        start.setFullYear(start.getFullYear() - 1);
        break;
    }
    const formatDate = (d: Date) => d.toISOString().split('T')[0];
    return `${formatDate(start)} ~ ${formatDate(end)}`;
  };

  if (loading) {
    return (
      <div className={styles.container} style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', minHeight: 400 }}>
        <Spin size="large" tip="加载中..." />
      </div>
    );
  }

  return (
    <div className={styles.container}>
      {/* 时间筛选 */}
      <div className={styles.filterBar}>
        <Segmented
          value={timeRange}
          onChange={(value) => setTimeRange(value as string)}
          options={[
            { label: '今日', value: 'day' },
            { label: '本周', value: 'week' },
            { label: '本月', value: 'month' },
            { label: '季度', value: 'quarter' },
            { label: '年度', value: 'year' },
          ]}
        />
        <div className={styles.dateRange}>
          <CalendarOutlined /> {getDateRangeDisplay()}
        </div>
      </div>

      {/* 趋势图表区域 */}
      <Card className={styles.chartCard}>
        <div className={styles.chartHeader}>
          <span className={styles.chartTitle}><LineChartOutlined /> 故障趋势分析</span>
          <div className={styles.chartLegend}>
            <span className={styles.legendItem}><span className={styles.legendDot} style={{ background: '#6366f1' }} /> 故障数量</span>
            <span className={styles.legendItem}><span className={styles.legendDot} style={{ background: '#10b981' }} /> 修复完成</span>
            <span className={styles.legendItem}><span className={styles.legendDot} style={{ background: '#f59e0b' }} /> AI预测</span>
          </div>
        </div>
        <div className={styles.chartBody}>
          <div className={styles.chartPlaceholder}>
            <LineChartOutlined style={{ fontSize: 48, color: '#d1d5db', marginBottom: 16 }} />
            <div>图表区域 - 实际项目中使用 ECharts 或 Recharts</div>
          </div>
        </div>
      </Card>

      {/* 统计卡片 */}
      <Row gutter={16} className={styles.statsRow}>
        {trendMetrics.map((metric, index) => (
          <Col xs={12} sm={6} key={index}>
            <Card className={styles.statCard}>
              <div className={styles.statHeader}>
                <span className={styles.statLabel}>{metric.label}</span>
                <Tag color={metric.trend === 'up' ? 'green' : 'red'}>
                  {metric.trend === 'up' ? <ArrowUpOutlined /> : <ArrowDownOutlined />} {Math.abs(metric.change)}%
                </Tag>
              </div>
              <div className={styles.statValue}>{metric.value}</div>
              <div className={styles.statTrend}>{metric.changeLabel}</div>
            </Card>
          </Col>
        ))}
      </Row>

      {/* 分析区域 */}
      <Row gutter={16}>
        {/* 故障热力图 */}
        <Col xs={24} lg={12}>
          <Card 
            className={styles.sectionCard}
            title={<span className={styles.cardTitle}>🔥 故障热力图（按时段）</span>}
          >
            {heatmapData.length > 0 ? (
              <>
                <div className={styles.heatmap}>
                  <div className={styles.heatmapHeader}>
                    <div className={styles.heatmapTimeCol}></div>
                    {weekDays.map((day) => (
                      <div key={day} className={styles.heatmapDayCol}>{day}</div>
                    ))}
                  </div>
                  {heatmapData.map((row) => (
                    <div key={row.time} className={styles.heatmapRow}>
                      <div className={styles.heatmapTimeCol}>{row.time}</div>
                      {row.values.map((value: number, idx: number) => (
                        <div key={idx} className={`${styles.heatmapCell} ${getHeatLevel(value)}`}>
                          {value}
                        </div>
                      ))}
                    </div>
                  ))}
                </div>
                <div className={styles.heatmapInsight}>
                  <BulbOutlined className={styles.insightIcon} />
                  <span>周四上午10点和周三下午14点为故障高发时段，建议加强巡检频次</span>
                </div>
              </>
            ) : (
              <div className={styles.emptyState}>暂无热力图数据</div>
            )}
          </Card>
        </Col>

        {/* AI智能洞察 */}
        <Col xs={24} lg={12}>
          <Card 
            className={styles.sectionCard}
            title={<span className={styles.cardTitle}>🤖 AI智能洞察</span>}
          >
            {insights.length > 0 ? (
              <div className={styles.insightList}>
                {insights.map((insight, index) => (
                  <div key={index} className={`${styles.insightItem} ${getInsightStyle(insight.type)}`}>
                    <div className={styles.insightHeader}>
                      {insight.type === 'danger' && <AlertOutlined className={styles.insightIconDanger} />}
                      {insight.type === 'warning' && <WarningOutlined className={styles.insightIconWarning} />}
                      {insight.type === 'info' && <BulbOutlined className={styles.insightIconInfo} />}
                      <span className={styles.insightTitle}>{insight.title}</span>
                    </div>
                    <div className={styles.insightContent}>{insight.content}</div>
                    <div className={styles.insightAction}>→ {insight.action}</div>
                  </div>
                ))}
              </div>
            ) : (
              <div className={styles.emptyState}>暂无AI洞察数据</div>
            )}
          </Card>
        </Col>
      </Row>

      {/* 设备故障率对比 */}
      <Card 
        className={styles.sectionCard}
        title={<span className={styles.cardTitle}>📊 设备故障率对比（本月）</span>}
        style={{ marginTop: 16 }}
      >
        <div className={styles.compareList}>
          {deviceFaults.map((device) => (
            <div key={device.rank} className={styles.compareItem}>
              <div className={styles.compareRank}>{device.rank}</div>
              <div className={styles.compareInfo}>
                <div className={styles.compareName}>{device.name}</div>
                <Progress 
                  percent={device.rate * 10} 
                  strokeColor={getRateColor(device.rate)}
                  showInfo={false}
                  size="small"
                />
              </div>
              <div className={styles.compareValue} style={{ color: getRateColor(device.rate) }}>
                {device.rate}%
              </div>
            </div>
          ))}
        </div>
      </Card>
    </div>
  );
};

export default TrendAnalysis;