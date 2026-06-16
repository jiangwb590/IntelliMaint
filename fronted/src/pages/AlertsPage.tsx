import React, { useEffect, useState, useCallback } from 'react';
import {
  Card, Table, Tag, Button, Space, Modal, Form, Input, Select, message,
  Badge, Spin, Empty, Tabs, Switch, InputNumber, Descriptions
} from 'antd';
import {
  AlertOutlined, ReloadOutlined, StopOutlined,
  ArrowUpOutlined, PlusOutlined, DeleteOutlined
} from '@ant-design/icons';
import {
  alertApi, AlertRecord, AlertGroup, AlertSuppressionConfig,
  RiskMatrixData, EnhancedAlertStats, AlertTrendPoint,
  ALERT_LEVEL_LABELS, ALERT_LEVEL_COLORS, SUPPRESSION_TYPE_LABELS
} from '@/services/predictionApi';
import RiskMatrixChart from '@/components/RiskMatrixChart';
import AlertTrendChart from '@/components/AlertTrendChart';
import AlertGroupCard from '@/components/AlertGroupCard';
import AlertStatsBar from '@/components/AlertStatsBar';
import styles from './AlertsPage.module.css';

const AlertsPage: React.FC = () => {
  // Data state
  const [loading, setLoading] = useState(false);
  const [alerts, setAlerts] = useState<AlertRecord[]>([]);
  const [groups, setGroups] = useState<AlertGroup[]>([]);
  const [suppressionConfigs, setSuppressionConfigs] = useState<AlertSuppressionConfig[]>([]);
  const [riskMatrix, setRiskMatrix] = useState<RiskMatrixData | null>(null);
  const [enhancedStats, setEnhancedStats] = useState<EnhancedAlertStats | null>(null);
  const [trend, setTrend] = useState<AlertTrendPoint[] | null>(null);
  const [activeTab, setActiveTab] = useState('risk-matrix');

  // Suppression config modal
  const [configModalVisible, setConfigModalVisible] = useState(false);
  const [editingConfig, setEditingConfig] = useState<AlertSuppressionConfig | null>(null);
  const [configForm] = Form.useForm();

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [alertsRes, statsRes, trendRes, matrixRes, groupsRes, configsRes] = await Promise.allSettled([
        alertApi.list(),
        alertApi.getEnhancedStats(),
        alertApi.getAlertTrend(),
        alertApi.getRiskMatrix(),
        alertApi.getAlertGroups(),
        alertApi.getSuppressionConfigs(),
      ]);

      if (alertsRes.status === 'fulfilled') setAlerts(alertsRes.value as unknown as AlertRecord[] || []);
      if (statsRes.status === 'fulfilled') setEnhancedStats(statsRes.value as unknown as EnhancedAlertStats);
      if (trendRes.status === 'fulfilled') setTrend(trendRes.value as unknown as AlertTrendPoint[]);
      if (matrixRes.status === 'fulfilled') setRiskMatrix(matrixRes.value as unknown as RiskMatrixData);
      if (groupsRes.status === 'fulfilled') setGroups(groupsRes.value as unknown as AlertGroup[] || []);
      if (configsRes.status === 'fulfilled') setSuppressionConfigs(configsRes.value as unknown as AlertSuppressionConfig[] || []);
    } catch (error) {
      console.error('加载预警数据失败:', error);
      message.error('加载预警数据失败');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleAcknowledge = async (id: string) => {
    try {
      await alertApi.acknowledge(id);
      message.success('预警已确认');
      loadData();
    } catch {
      message.error('确认失败');
    }
  };

  const handleBatchAcknowledge = async (ids: string[]) => {
    try {
      await alertApi.batchAcknowledge(ids);
      message.success('批量确认成功');
      loadData();
    } catch {
      message.error('批量确认失败');
    }
  };

  const handleResolveGroup = async (groupId: string) => {
    try {
      await alertApi.resolveAlertGroup(groupId);
      message.success('告警组已标记处理');
      loadData();
    } catch {
      message.error('操作失败');
    }
  };

  const handleEscalate = async (id: string) => {
    Modal.confirm({
      title: '升级告警',
      content: (
        <Select
          id="escalate-level-select"
          style={{ width: '100%' }}
          options={[
            { label: '严重', value: 'critical' },
            { label: '紧急', value: 'emergency' },
          ]}
          placeholder="选择升级目标级别"
        />
      ),
      onOk: async () => {
        const select = document.getElementById('escalate-level-select') as any;
        const value = select?.value || 'critical';
        try {
          await alertApi.escalateAlert(id, value);
          message.success('告警已升级');
          loadData();
        } catch {
          message.error('升级失败');
        }
      },
    });
  };

  // Suppression config CRUD
  const handleSaveConfig = async () => {
    try {
      const values = await configForm.validateFields();
      const payload = {
        ...values,
        configJson: values.configJsonRaw
          ? JSON.stringify(JSON.parse(values.configJsonRaw))
          : undefined,
      };
      delete payload.configJsonRaw;

      if (editingConfig) {
        await alertApi.updateSuppressionConfig(editingConfig.id, payload);
        message.success('策略已更新');
      } else {
        await alertApi.createSuppressionConfig(payload);
        message.success('策略已创建');
      }
      setConfigModalVisible(false);
      configForm.resetFields();
      setEditingConfig(null);
      loadData();
    } catch (e: any) {
      if (e.message) {
        message.error('请检查表单填写');
      }
    }
  };

  const handleDeleteConfig = async (id: string) => {
    Modal.confirm({
      title: '删除策略',
      content: '确定要删除该抑制策略吗？',
      onOk: async () => {
        try {
          await alertApi.deleteSuppressionConfig(id);
          message.success('策略已删除');
          loadData();
        } catch {
          message.error('删除失败');
        }
      },
    });
  };

  const openConfigModal = (config?: AlertSuppressionConfig) => {
    if (config) {
      setEditingConfig(config);
      configForm.setFieldsValue({
        name: config.name,
        suppressionType: config.suppressionType,
        enabled: config.enabled,
        priority: config.priority,
        configJsonRaw: config.configJson,
      });
    } else {
      setEditingConfig(null);
      configForm.resetFields();
      configForm.setFieldsValue({ enabled: true, priority: 100 });
    }
    setConfigModalVisible(true);
  };

  // Alert table columns
  const alertColumns = [
    {
      title: '时间',
      dataIndex: 'createdAt',
      key: 'createdAt',
      width: 160,
      render: (t: string) => new Date(t).toLocaleString('zh-CN'),
    },
    {
      title: '级别',
      dataIndex: 'alertLevel',
      key: 'alertLevel',
      width: 80,
      render: (level: string) => (
        <Tag color={ALERT_LEVEL_COLORS[level] || '#8c8c8c'}>
          {ALERT_LEVEL_LABELS[level] || level}
        </Tag>
      ),
    },
    {
      title: '标题',
      dataIndex: 'title',
      key: 'title',
      ellipsis: true,
      render: (title: string, record: AlertRecord) => (
        <Space>
          {record.suppressed && <Tag color="orange">抑制</Tag>}
          {record.escalatedFromId && <Tag color="red"><ArrowUpOutlined />升级</Tag>}
          <span>{title}</span>
        </Space>
      ),
    },
    {
      title: '状态',
      key: 'status',
      width: 100,
      render: (_: any, record: AlertRecord) => (
        record.suppressed
          ? <Badge status="default" text="已抑制" />
          : record.acknowledged
            ? <Badge status="success" text="已确认" />
            : <Badge status="warning" text="待处理" />
      ),
    },
    {
      title: '操作',
      key: 'action',
      width: 180,
      render: (_: any, record: AlertRecord) => (
        <Space size="small">
          {!record.acknowledged && !record.suppressed && (
            <Button size="small" type="primary" onClick={() => handleAcknowledge(record.id)}>
              确认
            </Button>
          )}
          {!record.escalatedFromId && !record.suppressed && (
            <Button size="small" icon={<ArrowUpOutlined />} onClick={() => handleEscalate(record.id)}>
              升级
            </Button>
          )}
          <Button size="small" onClick={() => {
            Modal.info({
              title: record.title,
              width: 600,
              content: (
                <Descriptions column={1} size="small" style={{ marginTop: 12 }}>
                  <Descriptions.Item label="级别">
                    <Tag color={ALERT_LEVEL_COLORS[record.alertLevel]}>
                      {ALERT_LEVEL_LABELS[record.alertLevel]}
                    </Tag>
                  </Descriptions.Item>
                  <Descriptions.Item label="详情">{record.message}</Descriptions.Item>
                  <Descriptions.Item label="时间">{new Date(record.createdAt).toLocaleString('zh-CN')}</Descriptions.Item>
                  {record.suppressed && (
                    <Descriptions.Item label="抑制原因">{record.suppressedReason}</Descriptions.Item>
                  )}
                  {record.acknowledged && (
                    <Descriptions.Item label="确认人">{record.acknowledgedBy}</Descriptions.Item>
                  )}
                </Descriptions>
              ),
            });
          }}>
            详情
          </Button>
        </Space>
      ),
    },
  ];

  // High risk equipment columns
  const highRiskColumns = [
    {
      title: '设备ID',
      dataIndex: 'equipmentId',
      key: 'equipmentId',
      width: 280,
      render: (id: string) => id.slice(0, 8) + '...',
    },
    {
      title: '故障概率',
      dataIndex: 'faultProbability',
      key: 'faultProbability',
      width: 120,
      render: (v: number) => `${v.toFixed(1)}%`,
    },
    {
      title: '影响等级',
      dataIndex: 'impactLevel',
      key: 'impactLevel',
      width: 100,
      render: (v: number) => {
        const labels = ['', '可忽略', '轻微', '中等', '严重', '灾难'];
        return <Tag color={v >= 4 ? 'red' : v >= 3 ? 'orange' : 'blue'}>{labels[v] || v}</Tag>;
      },
    },
    {
      title: '风险分数',
      dataIndex: 'riskScore',
      key: 'riskScore',
      width: 100,
      render: (v: number) => <span style={{ color: v >= 4 ? '#ff4d4f' : v >= 2 ? '#faad14' : '#52c41a', fontWeight: 600 }}>{v.toFixed(2)}</span>,
    },
  ];

  // Suppression config columns
  const configColumns = [
    {
      title: '策略名称',
      dataIndex: 'name',
      key: 'name',
    },
    {
      title: '类型',
      dataIndex: 'suppressionType',
      key: 'suppressionType',
      width: 120,
      render: (type: string) => <Tag>{SUPPRESSION_TYPE_LABELS[type] || type}</Tag>,
    },
    {
      title: '优先级',
      dataIndex: 'priority',
      key: 'priority',
      width: 80,
    },
    {
      title: '状态',
      dataIndex: 'enabled',
      key: 'enabled',
      width: 80,
      render: (enabled: boolean) => enabled
        ? <Badge status="success" text="启用" />
        : <Badge status="default" text="停用" />,
    },
    {
      title: '操作',
      key: 'action',
      width: 150,
      render: (_: any, record: AlertSuppressionConfig) => (
        <Space>
          <Button size="small" onClick={() => openConfigModal(record)}>编辑</Button>
          <Button size="small" danger icon={<DeleteOutlined />} onClick={() => handleDeleteConfig(record.id)}>删除</Button>
        </Space>
      ),
    },
  ];

  const tabItems = [
    {
      key: 'risk-matrix',
      label: '风险矩阵',
      children: (
        <div className={styles.tabContent}>
          <RiskMatrixChart data={riskMatrix} loading={loading} />
          {riskMatrix?.highRiskEquipment && riskMatrix.highRiskEquipment.length > 0 && (
            <div className={styles.highRiskTable}>
              <h4 style={{ marginBottom: 12 }}>高风险设备</h4>
              <Table
                dataSource={riskMatrix.highRiskEquipment}
                columns={highRiskColumns}
                rowKey="equipmentId"
                size="small"
                pagination={false}
              />
            </div>
          )}
        </div>
      ),
    },
    {
      key: 'alert-list',
      label: '告警列表',
      children: (
        <div className={styles.tabContent}>
          <Table
            dataSource={alerts}
            columns={alertColumns}
            rowKey="id"
            size="small"
            pagination={{ pageSize: 15 }}
            rowSelection={{
              onChange: (keys: React.Key[]) => {
                // Store selected for batch operations
              },
            }}
          />
        </div>
      ),
    },
    {
      key: 'alert-groups',
      label: '告警聚合',
      children: (
        <div className={styles.tabContent}>
          {groups.length > 0 ? (
            groups.map(g => (
              <AlertGroupCard key={g.id} group={g} onResolve={handleResolveGroup} />
            ))
          ) : (
            <Empty description="暂无活跃告警组" style={{ padding: '40px 0' }} />
          )}
        </div>
      ),
    },
    {
      key: 'suppression',
      label: '抑制策略',
      children: (
        <div className={styles.tabContent}>
          <div style={{ marginBottom: 16 }}>
            <Button type="primary" icon={<PlusOutlined />} onClick={() => openConfigModal()}>
              新增策略
            </Button>
          </div>
          <Table
            dataSource={suppressionConfigs}
            columns={configColumns}
            rowKey="id"
            size="small"
            pagination={false}
          />
        </div>
      ),
    },
  ];

  return (
    <div className={styles.alertsPage}>
      <div className={styles.header}>
        <div className={styles.headerTitle}>
          <AlertOutlined />
          <span>预警智能中心</span>
        </div>
        <Button icon={<ReloadOutlined />} onClick={loadData} loading={loading}>
          刷新
        </Button>
      </div>

      {/* 统计栏 */}
      <AlertStatsBar stats={enhancedStats} />

      {/* 主内容 */}
      <Card style={{ marginBottom: 16 }}>
        <Tabs
          activeKey={activeTab}
          onChange={setActiveTab}
          items={tabItems}
        />
      </Card>

      {/* 告警趋势图 */}
      <Card title="告警趋势">
        <AlertTrendChart data={trend} loading={loading} />
      </Card>

      {/* 抑制策略编辑弹窗 */}
      <Modal
        title={editingConfig ? '编辑抑制策略' : '新增抑制策略'}
        open={configModalVisible}
        onOk={handleSaveConfig}
        onCancel={() => {
          setConfigModalVisible(false);
          configForm.resetFields();
          setEditingConfig(null);
        }}
        width={560}
      >
        <Form form={configForm} layout="vertical" className={styles.suppressionForm}>
          <Form.Item name="name" label="策略名称" rules={[{ required: true, message: '请输入策略名称' }]}>
            <Input placeholder="如: 冷却抑制策略" />
          </Form.Item>
          <Form.Item name="suppressionType" label="抑制类型" rules={[{ required: true, message: '请选择抑制类型' }]}>
            <Select
              options={Object.entries(SUPPRESSION_TYPE_LABELS).map(([k, v]) => ({ label: v, value: k }))}
              placeholder="选择抑制类型"
              disabled={!!editingConfig}
            />
          </Form.Item>
          <Form.Item name="configJsonRaw" label="配置 (JSON)" rules={[{ required: true, message: '请输入配置JSON' }]}>
            <Input.TextArea
              rows={6}
              placeholder={'如: {"defaultCooldownMinutes":60, "levelOverrides":{"emergency":15}}'}
            />
          </Form.Item>
          <Form.Item name="priority" label="优先级 (越小越高)">
            <InputNumber min={1} max={999} style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="enabled" label="启用" valuePropName="checked">
            <Switch />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default AlertsPage;
