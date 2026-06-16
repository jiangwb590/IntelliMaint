import React, { useEffect, useState } from 'react';
import { Card, Row, Col, Statistic, Progress, Tag, Table, Empty, Spin, Button, Select, Space, Alert, Tabs } from 'antd';
import {
  DashboardOutlined,
  AlertOutlined,
  CheckCircleOutlined,
  ReloadOutlined,
  LineChartOutlined,
} from '@ant-design/icons';
import { LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, Legend } from 'recharts';
import { sensorDataApi } from '@/services/performanceApi';
import dayjs from 'dayjs';

interface SensorData {
  id: string;
  sensorType: string;
  sensorName: string;
  value: number;
  unit: string;
  timestamp: string;
  isAbnormal: boolean;
  thresholdMin?: number;
  thresholdMax?: number;
}

interface HealthScore {
  score: number;
  status: string;
  abnormalCount: number;
  sensorCount: number;
  sensorDetails: SensorData[];
  message: string;
}

interface TrendData {
  sensorType: string;
  dataPoints: Array<{
    timestamp: string;
    value: number;
    isAbnormal?: boolean;
  }>;
  statistics: {
    avg: number;
    min: number;
    max: number;
    count: number;
    abnormalCount?: number;
  };
}

interface SensorDataPanelProps {
  equipmentId: string;
  equipmentName?: string;
}

const SENSOR_TYPE_CONFIG: Record<string, { label: string; icon: string; color: string }> = {
  TEMPERATURE: { label: '温度', icon: '🌡️', color: '#ef4444' },
  PRESSURE: { label: '压力', icon: '⚡', color: '#6366f1' },
  VIBRATION: { label: '振动', icon: '📊', color: '#f59e0b' },
  VOLTAGE: { label: '电压', icon: '🔌', color: '#10b981' },
  CURRENT: { label: '电流', icon: '⚡', color: '#8b5cf6' },
  SPEED: { label: '转速', icon: '🔄', color: '#06b6d4' },
  FLOW: { label: '流量', icon: '💧', color: '#3b82f6' },
  LEVEL: { label: '液位', icon: '📏', color: '#14b8a6' },
};

const SensorDataPanel: React.FC<SensorDataPanelProps> = ({ equipmentId, equipmentName }) => {
  const [loading, setLoading] = useState(false);
  const [healthScore, setHealthScore] = useState<HealthScore | null>(null);
  const [sensorData, setSensorData] = useState<SensorData[]>([]);
  const [trendData, setTrendData] = useState<TrendData[]>([]);
  const [refreshInterval, setRefreshInterval] = useState<number>(0);
  const [timeRange, setTimeRange] = useState<string>('24h');
  const [activeTab, setActiveTab] = useState<string>('realtime');

  const loadSensorData = async () => {
    if (!equipmentId) return;
    
    setLoading(true);
    try {
      const [latestData, health] = await Promise.all([
        sensorDataApi.getLatest(equipmentId).catch(() => null),
        sensorDataApi.getHealthScore(equipmentId).catch(() => null),
      ]);

      if (latestData && Array.isArray(latestData)) {
        setSensorData(latestData);
      }

      if (health) {
        setHealthScore(health as unknown as HealthScore);
      }
    } catch (error) {
      console.error('加载传感器数据失败:', error);
    } finally {
      setLoading(false);
    }
  };

  const loadTrendData = async () => {
    if (!equipmentId) return;
    
    const end = dayjs();
    let start: dayjs.Dayjs;
    let interval = '1hour';

    switch (timeRange) {
      case '1h':
        start = end.subtract(1, 'hour');
        interval = '1min';
        break;
      case '6h':
        start = end.subtract(6, 'hour');
        interval = '15min';
        break;
      case '24h':
        start = end.subtract(24, 'hour');
        interval = '1hour';
        break;
      case '7d':
        start = end.subtract(7, 'day');
        interval = '6hour';
        break;
      case '30d':
        start = end.subtract(30, 'day');
        interval = '1day';
        break;
      default:
        start = end.subtract(24, 'hour');
    }

    try {
      const trends = await sensorDataApi.getTrends(equipmentId, {
        start: start.toISOString(),
        end: end.toISOString(),
        interval: interval as any,
      });
      
      if (trends && Array.isArray(trends)) {
        setTrendData(trends);
      }
    } catch (error) {
      console.error('加载趋势数据失败:', error);
    }
  };

  useEffect(() => {
    loadSensorData();
    loadTrendData();
  }, [equipmentId, timeRange]);

  // 自动刷新
  useEffect(() => {
    if (refreshInterval > 0) {
      const timer = setInterval(loadSensorData, refreshInterval * 1000);
      return () => clearInterval(timer);
    }
  }, [refreshInterval, equipmentId]);

  const getStatusColor = (status: string) => {
    switch (status) {
      case 'EXCELLENT': return '#10b981';
      case 'GOOD': return '#22c55e';
      case 'NORMAL': return '#f59e0b';
      case 'WARNING': return '#ef4444';
      case 'ATTENTION': return '#dc2626';
      default: return '#6b7280';
    }
  };

  const getStatusText = (status: string) => {
    switch (status) {
      case 'EXCELLENT': return '优秀';
      case 'GOOD': return '良好';
      case 'NORMAL': return '正常';
      case 'WARNING': return '警告';
      case 'ATTENTION': return '需关注';
      default: return '未知';
    }
  };

  const columns = [
    {
      title: '传感器',
      dataIndex: 'sensorType',
      key: 'sensorType',
      render: (type: string, record: SensorData) => {
        const config = SENSOR_TYPE_CONFIG[type] || { label: type, icon: '📡', color: '#6b7280' };
        return (
          <Space>
            <span style={{ fontSize: 18 }}>{config.icon}</span>
            <span>
              <div style={{ fontWeight: 500 }}>{config.label}</div>
              <div style={{ fontSize: 12, color: '#6b7280' }}>{record.sensorName}</div>
            </span>
          </Space>
        );
      },
    },
    {
      title: '当前值',
      dataIndex: 'value',
      key: 'value',
      render: (value: number, record: SensorData) => (
        <span style={{ 
          fontWeight: 600, 
          fontSize: 16,
          color: record.isAbnormal ? '#ef4444' : '#1f2937'
        }}>
          {value.toFixed(2)} {record.unit}
        </span>
      ),
    },
    {
      title: '阈值范围',
      key: 'threshold',
      render: (_: any, record: SensorData) => {
        if (record.thresholdMin === undefined && record.thresholdMax === undefined) {
          return <span style={{ color: '#9ca3af' }}>未设置</span>;
        }
        return (
          <span style={{ fontSize: 12 }}>
            {record.thresholdMin ?? '-'} ~ {record.thresholdMax ?? '-'} {record.unit}
          </span>
        );
      },
    },
    {
      title: '状态',
      dataIndex: 'isAbnormal',
      key: 'status',
      render: (isAbnormal: boolean) => (
        <Tag color={isAbnormal ? 'error' : 'success'}>
          {isAbnormal ? '异常' : '正常'}
        </Tag>
      ),
    },
    {
      title: '更新时间',
      dataIndex: 'timestamp',
      key: 'timestamp',
      render: (timestamp: string) => {
        const date = new Date(timestamp);
        return date.toLocaleString('zh-CN');
      },
    },
  ];

  // 趋势图表渲染
  const renderTrendChart = (trend: TrendData) => {
    const config = SENSOR_TYPE_CONFIG[trend.sensorType] || { label: trend.sensorType, color: '#6b7280' };
    
    const chartData = trend.dataPoints.map(p => ({
      time: new Date(p.timestamp).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }),
      value: p.value,
    }));

    return (
      <ResponsiveContainer width="100%" height={200}>
        <LineChart data={chartData}>
          <CartesianGrid strokeDasharray="3 3" />
          <XAxis dataKey="time" tick={{ fontSize: 10 }} />
          <YAxis tick={{ fontSize: 10 }} />
          <Tooltip />
          <Line 
            type="monotone" 
            dataKey="value" 
            stroke={config.color} 
            strokeWidth={2}
            dot={{ r: 3 }}
            activeDot={{ r: 5 }}
          />
        </LineChart>
      </ResponsiveContainer>
    );
  };

  if (loading && !healthScore) {
    return (
      <Card>
        <div style={{ textAlign: 'center', padding: 40 }}>
          <Spin size="large" />
        </div>
      </Card>
    );
  }

  return (
    <div>
      {/* 健康评分概览 */}
      <Card style={{ marginBottom: 16 }}>
        <Row gutter={24} align="middle">
          <Col xs={24} sm={6}>
            <div style={{ textAlign: 'center' }}>
              <Progress
                type="dashboard"
                percent={healthScore?.score ?? 0}
                strokeColor={getStatusColor(healthScore?.status || '')}
                format={(percent) => (
                  <div>
                    <div style={{ fontSize: 28, fontWeight: 700 }}>{percent}</div>
                    <div style={{ fontSize: 12, color: '#6b7280' }}>健康指数</div>
                  </div>
                )}
                size={120}
              />
            </div>
          </Col>
          <Col xs={24} sm={18}>
            <Row gutter={16}>
              <Col span={8}>
                <Statistic
                  title="传感器数量"
                  value={healthScore?.sensorCount ?? 0}
                  prefix={<DashboardOutlined />}
                />
              </Col>
              <Col span={8}>
                <Statistic
                  title="异常传感器"
                  value={healthScore?.abnormalCount ?? 0}
                  valueStyle={{ color: (healthScore?.abnormalCount ?? 0) > 0 ? '#ef4444' : '#10b981' }}
                  prefix={(healthScore?.abnormalCount ?? 0) > 0 ? <AlertOutlined /> : <CheckCircleOutlined />}
                />
              </Col>
              <Col span={8}>
                <div style={{ marginBottom: 8 }}>
                  <span style={{ color: '#6b7280', marginRight: 8 }}>状态:</span>
                  <Tag 
                    color={getStatusColor(healthScore?.status || '')}
                    style={{ fontSize: 14, padding: '4px 12px' }}
                  >
                    {getStatusText(healthScore?.status || '')}
                  </Tag>
                </div>
                {healthScore?.message && (
                  <div style={{ color: '#6b7280', fontSize: 13 }}>{healthScore.message}</div>
                )}
              </Col>
            </Row>
          </Col>
        </Row>
      </Card>

      {/* 操作栏 */}
      <Card size="small" style={{ marginBottom: 16 }}>
        <Space>
          <Button icon={<ReloadOutlined />} onClick={() => { loadSensorData(); loadTrendData(); }} loading={loading}>
            刷新数据
          </Button>
          <Select
            value={refreshInterval}
            onChange={setRefreshInterval}
            style={{ width: 150 }}
            options={[
              { value: 0, label: '不自动刷新' },
              { value: 10, label: '每10秒刷新' },
              { value: 30, label: '每30秒刷新' },
              { value: 60, label: '每60秒刷新' },
            ]}
          />
          <Select
            value={timeRange}
            onChange={setTimeRange}
            style={{ width: 120 }}
            options={[
              { value: '1h', label: '最近1小时' },
              { value: '6h', label: '最近6小时' },
              { value: '24h', label: '最近24小时' },
              { value: '7d', label: '最近7天' },
              { value: '30d', label: '最近30天' },
            ]}
          />
        </Space>
      </Card>

      {/* 异常告警 */}
      {healthScore?.abnormalCount && healthScore.abnormalCount > 0 && (
        <Alert
          message={`检测到 ${healthScore.abnormalCount} 项传感器异常`}
          description="请及时检查相关传感器并处理异常情况"
          type="warning"
          showIcon
          style={{ marginBottom: 16 }}
        />
      )}

      {/* 数据展示 */}
      <Tabs
        activeKey={activeTab}
        onChange={setActiveTab}
        items={[
          {
            key: 'realtime',
            label: '实时数据',
            children: (
              <Card>
                {sensorData.length > 0 ? (
                  <Table
                    dataSource={sensorData}
                    columns={columns}
                    rowKey="id"
                    pagination={false}
                    size="small"
                  />
                ) : (
                  <Empty
                    description="暂无传感器数据"
                    image={Empty.PRESENTED_IMAGE_SIMPLE}
                  >
                    <p style={{ color: '#9ca3af', fontSize: 12 }}>
                      请通过传感器数据接口推送数据
                    </p>
                  </Empty>
                )}
              </Card>
            ),
          },
          {
            key: 'trends',
            label: '趋势图表',
            icon: <LineChartOutlined />,
            children: (
              <Row gutter={[16, 16]}>
                {trendData.length > 0 ? trendData.map((trend) => {
                  const config = SENSOR_TYPE_CONFIG[trend.sensorType] || { label: trend.sensorType, icon: '📡' };
                  return (
                    <Col xs={24} lg={12} key={trend.sensorType}>
                      <Card 
                        title={
                          <Space>
                            <span style={{ fontSize: 18 }}>{config.icon}</span>
                            <span>{config.label}趋势</span>
                          </Space>
                        }
                        size="small"
                      >
                        {renderTrendChart(trend)}
                        <div style={{ marginTop: 8, textAlign: 'center', fontSize: 12, color: '#6b7280' }}>
                          平均: {trend.statistics.avg?.toFixed(2)} | 
                          最小: {trend.statistics.min?.toFixed(2)} | 
                          最大: {trend.statistics.max?.toFixed(2)}
                        </div>
                      </Card>
                    </Col>
                  );
                }) : (
                  <Col span={24}>
                    <Empty description="暂无趋势数据" />
                  </Col>
                )}
              </Row>
            ),
          },
        ]}
      />
    </div>
  );
};

export default SensorDataPanel;
