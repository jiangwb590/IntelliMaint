import React, { useState, useEffect } from 'react';
import { Card, Row, Col, Progress, Tag, Button, List, Avatar, Badge, Segmented, Spin, message } from 'antd';
import {
  RobotOutlined,
  FileTextOutlined,
  DatabaseOutlined,
  ThunderboltOutlined,
  CheckCircleOutlined,
  SyncOutlined,
  BookOutlined,
  ExperimentOutlined,
  ToolOutlined,
  BulbOutlined,
} from '@ant-design/icons';
import styles from './AIKnowledgeFactory.module.css';
import { knowledgeFactoryApi } from '@/services/knowledgeFactoryApi';

interface Source {
  id: string;
  name: string;
  icon: React.ReactNode;
  count: number;
  active: boolean;
}

interface ProcessItem {
  id: string;
  title: string;
  status: 'extracted' | 'processing' | 'pending';
  phenomenon: string;
  cause: string;
  solution: string;
  source: string;
  confidence: number;
}

interface KnowledgeItem {
  id: string;
  title: string;
  desc: string;
  tags: string[];
  type: 'sop' | 'case' | 'rule';
}

interface FactoryStats {
  totalKnowledgeCount: number;
  sopDocumentCount: number;
  faultCaseCount: number;
  todayProgress: number;
  todayTarget: number;
}

const AIKnowledgeFactory: React.FC = () => {
  const [loading, setLoading] = useState(true);
  const [activeSource, setActiveSource] = useState('workorders');
  
  // 状态数据
  const [stats, setStats] = useState<FactoryStats | null>(null);
  const [sources, setSources] = useState<Source[]>([]);
  const [processItems, setProcessItems] = useState<ProcessItem[]>([]);
  const [knowledgeItems, setKnowledgeItems] = useState<KnowledgeItem[]>([]);

  // 从后端API获取数据
  useEffect(() => {
    const fetchData = async () => {
      setLoading(true);
      try {
        // 并行请求多个API
        const [statsRes, sourcesRes, processRes, knowledgeRes] = await Promise.all([
          knowledgeFactoryApi.getStats().catch(() => null),
          knowledgeFactoryApi.getSources().catch(() => null),
          knowledgeFactoryApi.getProcessResults(undefined, 10).catch(() => null),
          knowledgeFactoryApi.getGeneratedKnowledge(undefined, 10).catch(() => null),
        ]);

        // 处理统计数据
        if (statsRes) {
          setStats(statsRes as any);
        }

        // 处理来源数据
        if (sourcesRes && Array.isArray(sourcesRes)) {
          const iconMap: Record<string, React.ReactNode> = {
            FileTextOutlined: <FileTextOutlined />,
            BookOutlined: <BookOutlined />,
            ToolOutlined: <ToolOutlined />,
            ExperimentOutlined: <ExperimentOutlined />,
          };
          setSources(sourcesRes.map((s: any) => ({
            id: s.id,
            name: s.name,
            icon: iconMap[s.icon] || <FileTextOutlined />,
            count: s.pendingCount || 0,
            active: s.active || false,
          })));
        }

        // 处理AI处理结果
        const processData = processRes && Array.isArray(processRes) ? processRes : (processRes?.data && Array.isArray(processRes.data) ? processRes.data : []);
        if (processData.length > 0) {
          setProcessItems(processData.map((p: any) => ({
            id: p.id,
            title: p.title || '未知故障',
            status: p.status || 'pending',
            phenomenon: p.phenomenon || '-',
            cause: p.cause || '-',
            solution: p.solution || '-',
            source: p.source || p.sourceName || '未知来源',
            confidence: p.confidence || 50,
          })));
        }

        // 处理生成的知识
        const knowledgeData = knowledgeRes && Array.isArray(knowledgeRes) ? knowledgeRes : (knowledgeRes?.data && Array.isArray(knowledgeRes.data) ? knowledgeRes.data : []);
        if (knowledgeData.length > 0) {
          setKnowledgeItems(knowledgeData.map((k: any) => ({
            id: k.id,
            title: k.title || '未知知识',
            desc: k.description || '-',
            tags: k.tags || [],
            type: k.type || 'sop',
          })));
        }
      } catch (error) {
        console.error('获取知识工厂数据失败:', error);
      } finally {
        setLoading(false);
      }
    };

    fetchData();
  }, []);

  // 确认知识入库
  const handleConfirm = async (resultId: string) => {
    try {
      await knowledgeFactoryApi.confirmKnowledge(resultId);
      message.success('知识已入库');
      // 从列表中移除已确认的项
      setProcessItems(prev => prev.filter(item => item.id !== resultId));
    } catch (error) {
      message.error('操作失败');
    }
  };

  // 忽略处理结果
  const handleIgnore = async (resultId: string) => {
    try {
      await knowledgeFactoryApi.ignoreResult(resultId);
      message.success('已忽略');
      setProcessItems(prev => prev.filter(item => item.id !== resultId));
    } catch (error) {
      message.error('操作失败');
    }
  };

  const getStatusTag = (status: string) => {
    const map: Record<string, { color: string; text: string }> = {
      extracted: { color: 'success', text: '已提取' },
      processing: { color: 'processing', text: '处理中' },
      pending: { color: 'default', text: '待处理' },
    };
    return <Tag color={map[status]?.color}>{map[status]?.text}</Tag>;
  };

  // 计算今日进度百分比
  const progressPercent = stats ? Math.round((stats.todayProgress / stats.todayTarget) * 100) : 80;

  if (loading) {
    return (
      <div className={styles.container} style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', minHeight: 400 }}>
        <Spin size="large" tip="加载中..." />
      </div>
    );
  }

  return (
    <div className={styles.container}>
      {/* AI工厂概览 */}
      <Card className={styles.overviewCard}>
        <div className={styles.factoryHeader}>
          <div className={styles.factoryTitle}>
            <RobotOutlined className={styles.factoryIcon} />
            <span>AI知识自动化生产线</span>
          </div>
          <div className={styles.factoryStats}>
            <div className={styles.factoryStat}>
              <span className={styles.factoryStatValue}>{stats?.totalKnowledgeCount || 0}</span>
              <span className={styles.factoryStatLabel}>知识条目</span>
            </div>
            <div className={styles.factoryStat}>
              <span className={styles.factoryStatValue}>{stats?.sopDocumentCount || 0}</span>
              <span className={styles.factoryStatLabel}>SOP文档</span>
            </div>
            <div className={styles.factoryStat}>
              <span className={styles.factoryStatValue}>{stats?.faultCaseCount || 0}</span>
              <span className={styles.factoryStatLabel}>故障案例</span>
            </div>
          </div>
        </div>

        {/* 生产流程 */}
        <div className={styles.flowSteps}>
          <div className={styles.flowStep}>
            <div className={styles.flowIcon}>📥</div>
            <div className={styles.flowTitle}>数据采集</div>
            <div className={styles.flowDesc}>工单记录、维修日志</div>
          </div>
          <div className={styles.flowArrow}>→</div>
          <div className={styles.flowStep}>
            <div className={styles.flowIcon}>🤖</div>
            <div className={styles.flowTitle}>AI理解</div>
            <div className={styles.flowDesc}>自然语言处理</div>
          </div>
          <div className={styles.flowArrow}>→</div>
          <div className={styles.flowStep}>
            <div className={styles.flowIcon}>🔍</div>
            <div className={styles.flowTitle}>知识抽取</div>
            <div className={styles.flowDesc}>故障-原因-方案</div>
          </div>
          <div className={styles.flowArrow}>→</div>
          <div className={styles.flowStep}>
            <div className={styles.flowIcon}>✅</div>
            <div className={styles.flowTitle}>人工审核</div>
            <div className={styles.flowDesc}>专家确认</div>
          </div>
          <div className={styles.flowArrow}>→</div>
          <div className={styles.flowStep}>
            <div className={styles.flowIcon}>📚</div>
            <div className={styles.flowTitle}>知识入库</div>
            <div className={styles.flowDesc}>向量存储</div>
          </div>
        </div>
      </Card>

      {/* 三栏布局 */}
      <Row gutter={16}>
        {/* 左栏：知识来源 */}
        <Col xs={24} lg={6}>
          <Card className={styles.sectionCard} title="📥 知识来源">
            <div className={styles.sourceList}>
              {sources.map((source) => (
                <div 
                  key={source.id}
                  className={`${styles.sourceItem} ${activeSource === source.id ? styles.sourceItemActive : ''}`}
                  onClick={() => setActiveSource(source.id)}
                >
                  <div className={styles.sourceIcon}>{source.icon}</div>
                  <div className={styles.sourceInfo}>
                    <div className={styles.sourceName}>{source.name}</div>
                    <div className={styles.sourceCount}>{source.count}条待处理</div>
                  </div>
                  {source.active && <Tag color="green">活跃</Tag>}
                </div>
              ))}
            </div>

            {/* 处理进度 */}
            <div className={styles.progressSection}>
              <div className={styles.progressRing}>
                <Progress 
                  type="circle" 
                  percent={progressPercent} 
                  strokeColor="#6366f1"
                  format={(percent) => <span className={styles.progressText}>{percent}%</span>}
                  size={60}
                />
              </div>
              <div className={styles.progressInfo}>
                <div className={styles.progressTitle}>今日处理进度</div>
                <div className={styles.progressDesc}>已处理 {stats?.todayProgress || 0}/{stats?.todayTarget || 0} 条工单</div>
              </div>
            </div>
          </Card>
        </Col>

        {/* 中栏：AI处理结果 */}
        <Col xs={24} lg={10}>
          <Card 
            className={styles.sectionCard}
            title={<span>🤖 AI处理结果</span>}
            extra={<span className={styles.cardExtra}>待审核 {processItems.length} 条</span>}
          >
            <div className={styles.processList}>
              {processItems.map((item) => (
                <div key={item.id} className={styles.processItem}>
                  <div className={styles.processHeader}>
                    <span className={styles.processTitle}>{item.title}</span>
                    {getStatusTag(item.status)}
                  </div>
                  <div className={styles.processContent}>
                    <div><strong>故障现象：</strong>{item.phenomenon}</div>
                    <div><strong>故障原因：</strong>{item.cause}</div>
                    <div><strong>解决方案：</strong>{item.solution}</div>
                  </div>
                  <div className={styles.processMeta}>
                    <span>来源: {item.source}</span>
                    <span>置信度: {item.confidence}%</span>
                  </div>
                  <div className={styles.processActions}>
                    <Button type="primary" size="small" onClick={() => handleConfirm(item.id)}>✓ 确认入库</Button>
                    <Button size="small">编辑修改</Button>
                    <Button size="small" onClick={() => handleIgnore(item.id)}>忽略</Button>
                  </div>
                </div>
              ))}
            </div>
          </Card>
        </Col>

        {/* 右栏：生成成果 */}
        <Col xs={24} lg={8}>
          <Card className={styles.sectionCard} title="✨ 今日生成">
            {/* 知识条目 */}
            <div className={styles.knowledgeSection}>
              <div className={styles.knowledgeLabel}>知识条目 ({knowledgeItems.length})</div>
              <div className={styles.knowledgeList}>
                {knowledgeItems.map((item) => (
                  <div key={item.id} className={styles.knowledgeItem}>
                    <div className={styles.knowledgeIcon}>
                      {item.type === 'sop' ? '💡' : '📋'}
                    </div>
                    <div className={styles.knowledgeContent}>
                      <div className={styles.knowledgeTitle}>{item.title}</div>
                      <div className={styles.knowledgeDesc}>{item.desc}</div>
                      <div className={styles.knowledgeTags}>
                        {item.tags.map((tag, idx) => (
                          <Tag key={idx} className={styles.knowledgeTag}>{tag}</Tag>
                        ))}
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </Card>
        </Col>
      </Row>
    </div>
  );
};

export default AIKnowledgeFactory;