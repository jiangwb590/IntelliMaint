import React, { useEffect, useState } from 'react';
import { Card, Descriptions, Button, List, Tag, Typography, message, Progress, Steps, Timeline, Spin, Row, Col, Statistic } from 'antd';
import { useParams, useNavigate } from 'react-router-dom';
import { CheckCircleOutlined, ClockCircleOutlined, ExclamationCircleOutlined, RobotOutlined } from '@ant-design/icons';
import axios from '../services/api';
import styles from './DiagnosisDetail.module.css';

const { Title, Text, Paragraph } = Typography;

interface SimilarCase {
  chunkId: string;
  content: string;
  score?: number;
  sourceType: string;
  sourceId: string;
  equipmentId?: string;
  title?: string;
  metadata?: Record<string, any>;
}

interface DiagnosisData {
  id: string;
  title: string;
  description: string;
  status: string;
  diagnosis?: string;
  solution?: string;
  equipmentId?: string;
  confidence?: number;
  agentCallChain?: any[];
  recommendedActions?: string[];
  sopSteps?: any[];
  riskLevel?: string;
  rootCause?: string;
  createdAt?: string;
}

const DiagnosisDetail: React.FC = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const [data, setData] = useState<DiagnosisData | null>(null);
  const [similarCases, setSimilarCases] = useState<SimilarCase[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    loadData();
  }, [id]);

  const loadData = async () => {
    setLoading(true);
    try {
      const res: any = await axios.get(`/diagnosis/${id}`);
      setData(res);

      const queryText = res?.description || res?.title;
      if (!queryText) {
        setSimilarCases([]);
        return;
      }

      const ragRes = await axios.post('/diagnosis/rag-search', {
        query: queryText,
        equipmentId: res?.equipmentId,
        topK: 5,
        searchType: 'hybrid',
      });
      setSimilarCases(Array.isArray(ragRes) ? ragRes : []);
    } catch (error) {
      message.error('加载诊断详情失败');
    } finally {
      setLoading(false);
    }
  };

  const goToSource = (item: SimilarCase) => {
    if (item.sourceType === 'diagnosis' && item.sourceId) {
      if (item.sourceId === id) {
        message.info('当前页面就是该来源诊断');
        return;
      }
      navigate(`/diagnosis/${item.sourceId}`);
      return;
    }

    if ((item.sourceType === 'fault' || item.sourceType === 'maintenance' || item.sourceType === 'spare') && item.equipmentId) {
      const tab = item.sourceType === 'fault' ? 'faults' : item.sourceType === 'maintenance' ? 'maintenance' : 'parts';
      navigate(`/equipment/${item.equipmentId}?tab=${tab}&sourceType=${item.sourceType}&sourceId=${item.sourceId}`);
      return;
    }

    message.warning('该引用缺少可跳转信息');
  };

  const getConfidenceColor = (confidence: number) => {
    if (confidence >= 80) return '#10b981';
    if (confidence >= 60) return '#f59e0b';
    return '#ef4444';
  };

  const getRiskColor = (risk: string) => {
    const colors: Record<string, string> = {
      critical: '#ef4444',
      high: '#f97316',
      medium: '#f59e0b',
      low: '#10b981',
    };
    return colors[risk?.toLowerCase()] || '#6b7280';
  };

  if (loading) {
    return (
      <div className={styles.container} style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', minHeight: 400 }}>
        <Spin size="large" tip="加载中..." />
      </div>
    );
  }

  if (!data) return null;

  return (
    <div className={styles.container}>
      {/* 基本信息 */}
      <Card title="诊断详情" extra={<Button onClick={() => navigate('/diagnosis')}>返回列表</Button>}>
        <Descriptions column={2}>
          <Descriptions.Item label="标题" span={2}>{data.title}</Descriptions.Item>
          <Descriptions.Item label="描述" span={2}>{data.description}</Descriptions.Item>
          <Descriptions.Item label="状态">
            <Tag color={data.status === 'completed' ? 'success' : 'processing'}>
              {data.status === 'completed' ? '已完成' : '处理中'}
            </Tag>
          </Descriptions.Item>
          <Descriptions.Item label="风险级别">
            {data.riskLevel ? (
              <Tag color={getRiskColor(data.riskLevel)}>{data.riskLevel.toUpperCase()}</Tag>
            ) : '-'}
          </Descriptions.Item>
          <Descriptions.Item label="创建时间">{data.createdAt || '-'}</Descriptions.Item>
          <Descriptions.Item label="置信度">
            {data.confidence !== undefined ? (
              <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <Progress 
                  percent={data.confidence} 
                  size="small" 
                  style={{ width: 100 }}
                  strokeColor={getConfidenceColor(data.confidence)}
                />
                <Text strong style={{ color: getConfidenceColor(data.confidence) }}>
                  {data.confidence.toFixed(1)}%
                </Text>
              </div>
            ) : '-'}
          </Descriptions.Item>
          <Descriptions.Item label="根因分析" span={2}>
            {data.rootCause || data.diagnosis || '分析中...'}
          </Descriptions.Item>
          <Descriptions.Item label="解决方案" span={2}>
            {data.solution || '生成中...'}
          </Descriptions.Item>
        </Descriptions>
      </Card>

      {/* 置信度和统计 */}
      {data.confidence !== undefined && (
        <Row gutter={16} style={{ marginTop: 16 }}>
          <Col span={8}>
            <Card>
              <Statistic
                title="诊断置信度"
                value={data.confidence}
                suffix="%"
                valueStyle={{ color: getConfidenceColor(data.confidence) }}
              />
            </Card>
          </Col>
          <Col span={8}>
            <Card>
              <Statistic
                title="智能体调用次数"
                value={data.agentCallChain?.length || 0}
                prefix={<RobotOutlined />}
              />
            </Card>
          </Col>
          <Col span={8}>
            <Card>
              <Statistic
                title="相似案例"
                value={similarCases.length}
                prefix={<CheckCircleOutlined />}
              />
            </Card>
          </Col>
        </Row>
      )}

      {/* 智能体诊断过程 */}
      {data.agentCallChain && data.agentCallChain.length > 0 && (
        <Card title="智能体诊断过程" style={{ marginTop: 16 }}>
          <Timeline
            items={data.agentCallChain.map((agent: any, index: number) => ({
              color: agent.status === 'success' ? 'green' : agent.status === 'error' ? 'red' : 'blue',
              dot: agent.status === 'success' ? <CheckCircleOutlined /> : 
                   agent.status === 'error' ? <ExclamationCircleOutlined /> : 
                   <ClockCircleOutlined />,
              children: (
                <div>
                  <div style={{ fontWeight: 600, marginBottom: 4 }}>
                    {index + 1}. {agent.agentName || agent.agent || '智能体'}
                    {agent.confidence && (
                      <Tag color="blue" style={{ marginLeft: 8 }}>置信度: {agent.confidence.toFixed(1)}%</Tag>
                    )}
                  </div>
                  {agent.output && (
                    <Paragraph ellipsis={{ rows: 3 }} style={{ marginBottom: 0, color: '#666' }}>
                      {typeof agent.output === 'string' ? agent.output : JSON.stringify(agent.output)}
                    </Paragraph>
                  )}
                  {agent.reasoning && (
                    <Paragraph ellipsis={{ rows: 2 }} style={{ marginBottom: 0, color: '#888', fontSize: 12 }}>
                      推理: {agent.reasoning}
                    </Paragraph>
                  )}
                </div>
              ),
            }))}
          />
        </Card>
      )}

      {/* 建议操作 */}
      {data.recommendedActions && data.recommendedActions.length > 0 && (
        <Card title="建议操作" style={{ marginTop: 16 }}>
          <Steps
            direction="vertical"
            current={-1}
            items={data.recommendedActions.map((action, index) => ({
              title: `步骤 ${index + 1}`,
              description: action,
              status: 'wait',
            }))}
          />
        </Card>
      )}

      {/* SOP执行步骤 */}
      {data.sopSteps && data.sopSteps.length > 0 && (
        <Card title="SOP执行步骤" style={{ marginTop: 16 }}>
          <List
            dataSource={data.sopSteps}
            renderItem={(step: any, index: number) => (
              <List.Item>
                <List.Item.Meta
                  avatar={
                    <div style={{
                      width: 32,
                      height: 32,
                      borderRadius: '50%',
                      backgroundColor: step.done ? '#10b981' : '#f59e0b',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: 'white',
                      fontWeight: 600,
                    }}>
                      {index + 1}
                    </div>
                  }
                  title={step.text || step.action || step}
                  description={step.source && <Tag>{step.source}</Tag>}
                />
              </List.Item>
            )}
          />
        </Card>
      )}

      {/* 相似案例引用 */}
      <Card title="相似案例引用" style={{ marginTop: 16 }}>
        <List
          dataSource={similarCases}
          locale={{ emptyText: '暂无相似案例' }}
          renderItem={(item) => {
            const isCurrentDiagnosisSource = item.sourceType === 'diagnosis' && item.sourceId === id;
            return (
              <List.Item>
                <List.Item.Meta
                  title={
                    <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
                      <span>{item.title || '未命名案例'}</span>
                      <Tag>{item.sourceType}</Tag>
                      {isCurrentDiagnosisSource && <Tag color="green">当前来源</Tag>}
                      {typeof item.score === 'number' && <Tag color="blue">score: {item.score.toFixed(4)}</Tag>}
                      {(item.sourceType === 'diagnosis' || item.equipmentId) && (
                        <Button
                          type="link"
                          size="small"
                          disabled={isCurrentDiagnosisSource}
                          onClick={() => goToSource(item)}
                        >
                          {isCurrentDiagnosisSource ? '当前页' : '查看来源'}
                        </Button>
                      )}
                    </div>
                  }
                  description={
                    <div>
                      <Paragraph ellipsis={{ rows: 3 }} style={{ marginBottom: 6 }}>
                        {item.content}
                      </Paragraph>
                      <Text type="secondary">sourceId: {item.sourceId}</Text>
                    </div>
                  }
                />
              </List.Item>
            );
          }}
        />
      </Card>
    </div>
  );
};

export default DiagnosisDetail;