import React, { useEffect, useState } from 'react';
import {
  Card, Row, Col, Statistic, Progress, Tag, Table, List, Badge, Button, Space, 
  Alert, Spin, Empty, Tooltip, Typography, Modal
} from 'antd';
import {
  DashboardOutlined, WarningOutlined, CheckCircleOutlined, ExclamationCircleOutlined,
  ReloadOutlined, RobotOutlined, AlertOutlined, ToolOutlined
} from '@ant-design/icons';
import { predictionApi, alertApi } from '@/services/predictionApi';
import { useNavigate } from 'react-router-dom';

const { Title, Text } = Typography;

interface PredictionResult {
  id: string;
  equipmentId: string;
  equipmentCode: string;
  equipmentName: string;
  faultProbability: number;
  predictedFaultType: string;
  remainingLifeHours: number;
  anomalyScore: number;
  confidence: number;
  riskLevel: string;
  factors: string[];
  recommendation: string;
  createdAt: string;
}

interface AlertRecord {
  id: string;
  equipmentId: string;
  alertLevel: string;
  title: string;
  message: string;
  acknowledged: boolean;
  createdAt: string;
}

interface Statistics {
  riskDistribution: { low: number; medium: number; high: number; critical: number };
  totalPredictions: number;
}

const PredictionOverviewPage: React.FC = () => {
  const [loading, setLoading] = useState(false);
  const [highRiskEquipment, setHighRiskEquipment] = useState<PredictionResult[]>([]);
  const [statistics, setStatistics] = useState<Statistics | null>(null);
  const [alerts, setAlerts] = useState<AlertRecord[]>([]);
  const [selectedEquipment, setSelectedEquipment] = useState<PredictionResult | null>(null);
  const [detailVisible, setDetailVisible] = useState(false);
  
  const navigate = useNavigate();

  const loadData = async () => {
    setLoading(true);
    try {
      const [riskData, statsData, alertData] = await Promise.all([
        predictionApi.getHighRiskEquipment(24).catch(() => [] as PredictionResult[]),
        predictionApi.getStatistics(24).catch(() => null),
        alertApi.getUnacknowledged().catch(() => [] as AlertRecord[]),
      ]);
      
      setHighRiskEquipment(riskData as PredictionResult[]);
      setStatistics(statsData as Statistics);
      setAlerts(alertData as AlertRecord[]);
    } catch (error) {
      console.error('加载数据失败:', error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const getRiskColor = (level: string) => {
    switch (level) {
      case 'critical': return '#ff4d4f';
      case 'high': return '#fa8c16';
      case 'medium': return '#faad14';
      case 'low': return '#52c41a';
      default: return '#8c8c8c';
    }
  };

  const getRiskText = (level: string) => {
    switch (level) {
      case 'critical': return '紧急';
      case 'high': return '高风险';
      case 'medium': return '中等';
      case 'low': return '低风险';
      default: return '未知';
    }
  };

  const getAlertColor = (level: string) => {
    switch (level) {
      case 'emergency': return '#ff4d4f';
      case 'critical': return '#fa8c16';
      case 'warning': return '#faad14';
      case 'info': return '#1890ff';
      default: return '#8c8c8c';
    }
  };

  const columns = [
    {
      title: '设备',
      dataIndex: 'equipmentName',
      key: 'equipmentName',
      render: (text: string, record: PredictionResult) => (
        <a onClick={() => {
          setSelectedEquipment(record);
          setDetailVisible(true);
        }}>
          {text}
        </a>
      ),
    },
    {
      title: '设备编码',
      dataIndex: 'equipmentCode',
      key: 'equipmentCode',
    },
    {
      title: '故障概率',
      dataIndex: 'faultProbability',
      key: 'faultProbability',
      render: (value: number) => (
        <Progress 
          percent={value} 
          size="small" 
          strokeColor={value > 70 ? '#ff4d4f' : value > 40 ? '#faad14' : '#52c41a'}
          format={p => `${p}%`}
        />
      ),
    },
    {
      title: '风险级别',
      dataIndex: 'riskLevel',
      key: 'riskLevel',
      render: (level: string) => (
        <Tag color={getRiskColor(level)}>{getRiskText(level)}</Tag>
      ),
    },
    {
      title: '预测故障',
      dataIndex: 'predictedFaultType',
      key: 'predictedFaultType',
    },
    {
      title: '剩余寿命',
      dataIndex: 'remainingLifeHours',
      key: 'remainingLifeHours',
      render: (hours: number) => {
        const days = Math.floor(hours / 24);
        return days > 0 ? `${days}天` : `${hours}小时`;
      },
    },
    {
      title: '操作',
      key: 'action',
      render: (_: any, record: PredictionResult) => (
        <Space>
          <Button size="small" onClick={() => navigate(`/equipment/${record.equipmentId}`)}>
            查看设备
          </Button>
        </Space>
      ),
    },
  ];

  return (
    <div style={{ padding: 24 }}>
      <Card 
        title={
          <Space>
            <RobotOutlined />
            <span>预测性维护概览</span>
          </Space>
        }
        extra={
          <Button icon={<ReloadOutlined />} onClick={loadData} loading={loading}>
            刷新
          </Button>
        }
      >
        {/* 统计卡片 */}
        <Row gutter={16} style={{ marginBottom: 24 }}>
          <Col xs={12} sm={6}>
            <Card>
              <Statistic
                title="紧急"
                value={statistics?.riskDistribution?.critical || 0}
                valueStyle={{ color: '#ff4d4f' }}
                prefix={<AlertOutlined />}
              />
            </Card>
          </Col>
          <Col xs={12} sm={6}>
            <Card>
              <Statistic
                title="高风险"
                value={statistics?.riskDistribution?.high || 0}
                valueStyle={{ color: '#fa8c16' }}
                prefix={<WarningOutlined />}
              />
            </Card>
          </Col>
          <Col xs={12} sm={6}>
            <Card>
              <Statistic
                title="中等风险"
                value={statistics?.riskDistribution?.medium || 0}
                valueStyle={{ color: '#faad14' }}
                prefix={<ExclamationCircleOutlined />}
              />
            </Card>
          </Col>
          <Col xs={12} sm={6}>
            <Card>
              <Statistic
                title="低风险"
                value={statistics?.riskDistribution?.low || 0}
                valueStyle={{ color: '#52c41a' }}
                prefix={<CheckCircleOutlined />}
              />
            </Card>
          </Col>
        </Row>

        {/* 未确认预警 */}
        {alerts.length > 0 && (
          <Alert
            message={`有 ${alerts.length} 条未确认预警`}
            description={
              <List
                size="small"
                dataSource={alerts.slice(0, 3)}
                renderItem={(item: AlertRecord) => (
                  <List.Item>
                    <Badge color={getAlertColor(item.alertLevel)} />
                    <Text strong>{item.title}</Text>
                    <Text type="secondary" style={{ marginLeft: 8 }}>
                      {new Date(item.createdAt).toLocaleString('zh-CN')}
                    </Text>
                  </List.Item>
                )}
              />
            }
            type="warning"
            showIcon
            style={{ marginBottom: 16 }}
            action={
              <Button size="small" onClick={() => navigate('/alerts')}>
                查看全部
              </Button>
            }
          />
        )}

        {/* 高风险设备表格 */}
        <Title level={5} style={{ marginBottom: 16 }}>
          <WarningOutlined style={{ color: '#fa8c16', marginRight: 8 }} />
          高风险设备（24小时内）
        </Title>
        
        {loading ? (
          <div style={{ textAlign: 'center', padding: 40 }}>
            <Spin size="large" />
          </div>
        ) : highRiskEquipment.length > 0 ? (
          <Table
            dataSource={highRiskEquipment}
            columns={columns}
            rowKey="id"
            pagination={{ pageSize: 10 }}
          />
        ) : (
          <Empty description="暂无高风险设备" />
        )}
      </Card>

      {/* 设备预测详情Modal */}
      <Modal
        title={selectedEquipment?.equipmentName}
        open={detailVisible}
        onCancel={() => setDetailVisible(false)}
        footer={[
          <Button key="close" onClick={() => setDetailVisible(false)}>
            关闭
          </Button>,
          <Button key="detail" type="primary" onClick={() => {
            setDetailVisible(false);
            navigate(`/equipment/${selectedEquipment?.equipmentId}`);
          }}>
            设备详情
          </Button>,
        ]}
        width={600}
      >
        {selectedEquipment && (
          <div>
            <Row gutter={[16, 16]}>
              <Col span={12}>
                <Statistic
                  title="故障概率"
                  value={selectedEquipment.faultProbability}
                  suffix="%"
                  valueStyle={{ 
                    color: getRiskColor(selectedEquipment.riskLevel)
                  }}
                />
              </Col>
              <Col span={12}>
                <Statistic
                  title="置信度"
                  value={selectedEquipment.confidence}
                  suffix="%"
                />
              </Col>
            </Row>
            
            <div style={{ marginTop: 16, marginBottom: 16 }}>
              <Text strong>风险级别：</Text>
              <Tag color={getRiskColor(selectedEquipment.riskLevel)} style={{ marginLeft: 8 }}>
                {getRiskText(selectedEquipment.riskLevel)}
              </Tag>
            </div>

            <div style={{ marginBottom: 16 }}>
              <Text strong>预测故障类型：</Text>
              <Text>{selectedEquipment.predictedFaultType || '无'}</Text>
            </div>

            <div style={{ marginBottom: 16 }}>
              <Text strong>剩余寿命：</Text>
              <Text>
                {selectedEquipment.remainingLifeHours 
                  ? `${Math.floor(selectedEquipment.remainingLifeHours / 24)}天` 
                  : '计算中...'}
              </Text>
            </div>

            {selectedEquipment.factors && selectedEquipment.factors.length > 0 && (
              <div style={{ marginBottom: 16 }}>
                <Text strong>影响因素：</Text>
                <ul style={{ marginTop: 8 }}>
                  {selectedEquipment.factors.map((factor, index) => (
                    <li key={index}>{factor}</li>
                  ))}
                </ul>
              </div>
            )}

            {selectedEquipment.recommendation && (
              <Alert
                message="建议"
                description={selectedEquipment.recommendation}
                type="info"
                showIcon
              />
            )}
          </div>
        )}
      </Modal>
    </div>
  );
};

export default PredictionOverviewPage;
