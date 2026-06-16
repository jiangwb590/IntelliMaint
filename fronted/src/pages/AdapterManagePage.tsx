import React, { useEffect, useState } from 'react';
import {
  Card, Table, Button, Space, Tag, Modal, Form, Input, Select, Switch,
  message, Popconfirm, Badge, Descriptions, Spin, Tabs, Alert, Tooltip
} from 'antd';
import {
  PlusOutlined, PlayCircleOutlined, PauseCircleOutlined,
  DeleteOutlined, ReloadOutlined, ApiOutlined, SettingOutlined,
  CheckCircleOutlined, CloseCircleOutlined, ExclamationCircleOutlined
} from '@ant-design/icons';
import { adapterApi } from '@/services/performanceApi';

interface AdapterType {
  type: string;
  name: string;
  description: string;
}

interface AdapterConfig {
  id: string;
  adapterType: string;
  name: string;
  description?: string;
  enabled: boolean;
  pollIntervalSeconds?: number;
  config?: Record<string, any>;
  status: string;
  lastRunTime?: string;
  lastError?: string;
  createdAt?: string;
  updatedAt?: string;
}

interface AdapterStatus {
  status: string;
  health?: {
    status: string;
    connected?: boolean;
    lastSuccessTime?: string;
    lastErrorMessage?: string;
    details?: string;
  };
  statistics?: {
    totalDataCount: number;
    successCount: number;
    failureCount: number;
    lastDataTime?: string;
  };
}

const AdapterManagePage: React.FC = () => {
  const [loading, setLoading] = useState(false);
  const [adapters, setAdapters] = useState<AdapterConfig[]>([]);
  const [types, setTypes] = useState<AdapterType[]>([]);
  const [statusMap, setStatusMap] = useState<Record<string, AdapterStatus>>({});
  
  const [modalVisible, setModalVisible] = useState(false);
  const [editingAdapter, setEditingAdapter] = useState<AdapterConfig | null>(null);
  const [form] = Form.useForm();
  const [selectedType, setSelectedType] = useState<string>('');
  const [saving, setSaving] = useState(false);

  // 加载数据
  const loadData = async () => {
    setLoading(true);
    try {
      const [typesData, adaptersData, statusData] = await Promise.all([
        adapterApi.getTypes().catch(() => [] as AdapterType[]),
        adapterApi.list().catch(() => [] as AdapterConfig[]),
        adapterApi.getAllStatus().catch(() => ({})),
      ]);
      setTypes(typesData as AdapterType[]);
      setAdapters(adaptersData as AdapterConfig[]);
      setStatusMap(statusData || {});
    } catch (error) {
      message.error('加载数据失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  // 打开创建/编辑弹窗
  const openModal = (adapter?: AdapterConfig) => {
    setEditingAdapter(adapter || null);
    setSelectedType(adapter?.adapterType || '');
    
    if (adapter) {
      form.setFieldsValue({
        adapterType: adapter.adapterType,
        name: adapter.name,
        description: adapter.description,
        enabled: adapter.enabled,
        pollIntervalSeconds: adapter.pollIntervalSeconds || 60,
        ...adapter.config,
      });
    } else {
      form.resetFields();
      form.setFieldsValue({ enabled: true, pollIntervalSeconds: 60 });
    }
    
    setModalVisible(true);
  };

  // 保存适配器
  const handleSave = async () => {
    try {
      const values = await form.validateFields();
      setSaving(true);

      const { adapterType, name, description, enabled, pollIntervalSeconds, ...config } = values;
      
      const data = {
        adapterType,
        name,
        description,
        enabled,
        pollIntervalSeconds,
        config,
      };

      if (editingAdapter) {
        await adapterApi.update(editingAdapter.id, data);
        message.success('更新成功');
      } else {
        await adapterApi.create(data);
        message.success('创建成功');
      }

      setModalVisible(false);
      loadData();
    } catch (error: any) {
      message.error(error.message || '保存失败');
    } finally {
      setSaving(false);
    }
  };

  // 删除适配器
  const handleDelete = async (id: string) => {
    try {
      await adapterApi.delete(id);
      message.success('删除成功');
      loadData();
    } catch (error) {
      message.error('删除失败');
    }
  };

  // 启动/停止适配器
  const handleToggle = async (id: string, action: 'start' | 'stop') => {
    try {
      if (action === 'start') {
        await adapterApi.start(id);
        message.success('启动成功');
      } else {
        await adapterApi.stop(id);
        message.success('停止成功');
      }
      loadData();
    } catch (error: any) {
      message.error(error.message || '操作失败');
    }
  };

  // 状态标签
  const renderStatusTag = (status: string) => {
    const config: Record<string, { color: string; icon: React.ReactNode }> = {
      RUNNING: { color: 'success', icon: <CheckCircleOutlined /> },
      STOPPED: { color: 'default', icon: <PauseCircleOutlined /> },
      ERROR: { color: 'error', icon: <ExclamationCircleOutlined /> },
    };
    const c = config[status] || config.STOPPED;
    return <Tag color={c.color} icon={c.icon}>{status}</Tag>;
  };

  // 适配器类型配置表单
  const renderConfigForm = () => {
    switch (selectedType) {
      case 'REST_API':
        return (
          <>
            <Form.Item name="baseUrl" label="API地址" rules={[{ required: true }]}>
              <Input placeholder="https://api.example.com" />
            </Form.Item>
            <Form.Item name="authType" label="认证方式">
              <Select options={[
                { value: 'NONE', label: '无认证' },
                { value: 'BASIC', label: 'Basic认证' },
                { value: 'BEARER', label: 'Bearer Token' },
                { value: 'API_KEY', label: 'API Key' },
              ]} />
            </Form.Item>
            <Form.Item name="dataEndpoint" label="数据端点">
              <Input placeholder="/api/sensors" />
            </Form.Item>
            <Form.Item name="httpMethod" label="请求方法">
              <Select options={[
                { value: 'GET', label: 'GET' },
                { value: 'POST', label: 'POST' },
              ]} />
            </Form.Item>
          </>
        );
      case 'MQTT':
        return (
          <>
            <Form.Item name="brokerUrl" label="Broker地址" rules={[{ required: true }]}>
              <Input placeholder="tcp://localhost:1883" />
            </Form.Item>
            <Form.Item name="topics" label="订阅主题">
              <Input placeholder="sensors/#,devices/+" />
            </Form.Item>
            <Form.Item name="username" label="用户名">
              <Input />
            </Form.Item>
            <Form.Item name="password" label="密码">
              <Input.Password />
            </Form.Item>
            <Form.Item name="qos" label="QoS级别">
              <Select options={[
                { value: 0, label: '0 - 最多一次' },
                { value: 1, label: '1 - 至少一次' },
                { value: 2, label: '2 - 恰好一次' },
              ]} />
            </Form.Item>
          </>
        );
      case 'OPC_UA':
        return (
          <>
            <Form.Item name="endpointUrl" label="端点地址" rules={[{ required: true }]}>
              <Input placeholder="opc.tcp://192.168.1.100:4840" />
            </Form.Item>
            <Form.Item name="nodeIds" label="节点ID">
              <Input placeholder="ns=2;s=Device1.Temperature" />
            </Form.Item>
            <Form.Item name="username" label="用户名">
              <Input />
            </Form.Item>
            <Form.Item name="password" label="密码">
              <Input.Password />
            </Form.Item>
          </>
        );
      case 'JDBC':
        return (
          <>
            <Form.Item name="driverClassName" label="驱动类" rules={[{ required: true }]}>
              <Input placeholder="org.postgresql.Driver" />
            </Form.Item>
            <Form.Item name="jdbcUrl" label="连接URL" rules={[{ required: true }]}>
              <Input placeholder="jdbc:postgresql://localhost:5432/scada" />
            </Form.Item>
            <Form.Item name="username" label="用户名">
              <Input />
            </Form.Item>
            <Form.Item name="password" label="密码">
              <Input.Password />
            </Form.Item>
            <Form.Item name="tableName" label="数据表">
              <Input placeholder="scada_sensor_data" />
            </Form.Item>
            <Form.Item name="equipmentCodeField" label="设备编码字段">
              <Input placeholder="device_code" />
            </Form.Item>
            <Form.Item name="sensorTypeField" label="传感器类型字段">
              <Input placeholder="sensor_type" />
            </Form.Item>
            <Form.Item name="valueField" label="数值字段">
              <Input placeholder="reading_value" />
            </Form.Item>
            <Form.Item name="timestampField" label="时间戳字段">
              <Input placeholder="record_time" />
            </Form.Item>
            <Form.Item name="incrementalField" label="增量字段(可选)">
              <Input placeholder="id" />
            </Form.Item>
            <Form.Item name="incrementalStartTime" label="增量起始值(可选)">
              <Input placeholder="0" />
            </Form.Item>
          </>
        );
      default:
        return null;
    }
  };

  const columns = [
    {
      title: '名称',
      dataIndex: 'name',
      key: 'name',
      render: (text: string, record: AdapterConfig) => (
        <Space>
          <ApiOutlined />
          <span>{text}</span>
        </Space>
      ),
    },
    {
      title: '类型',
      dataIndex: 'adapterType',
      key: 'adapterType',
      render: (type: string) => {
        const t = types.find(x => x.type === type);
        return <Tag>{t?.name || type}</Tag>;
      },
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      render: (status: string) => renderStatusTag(status),
    },
    {
      title: '启用',
      dataIndex: 'enabled',
      key: 'enabled',
      render: (enabled: boolean) => (
        <Badge status={enabled ? 'success' : 'default'} text={enabled ? '是' : '否'} />
      ),
    },
    {
      title: '采集间隔',
      dataIndex: 'pollIntervalSeconds',
      key: 'pollIntervalSeconds',
      render: (seconds: number) => seconds ? `${seconds}秒` : '-',
    },
    {
      title: '数据统计',
      key: 'statistics',
      render: (_: any, record: AdapterConfig) => {
        const status = statusMap[record.id];
        if (!status?.statistics) return '-';
        const stats = status.statistics;
        return (
          <Tooltip title={`成功: ${stats.successCount}, 失败: ${stats.failureCount}`}>
            <span>总计: {stats.totalDataCount?.toLocaleString()}</span>
          </Tooltip>
        );
      },
    },
    {
      title: '最后运行',
      dataIndex: 'lastRunTime',
      key: 'lastRunTime',
      render: (time: string) => time ? new Date(time).toLocaleString('zh-CN') : '-',
    },
    {
      title: '操作',
      key: 'action',
      render: (_: any, record: AdapterConfig) => (
        <Space>
          {record.status === 'RUNNING' ? (
            <Button size="small" icon={<PauseCircleOutlined />} onClick={() => handleToggle(record.id, 'stop')}>
              停止
            </Button>
          ) : (
            <Button size="small" type="primary" icon={<PlayCircleOutlined />} onClick={() => handleToggle(record.id, 'start')}>
              启动
            </Button>
          )}
          <Button size="small" icon={<SettingOutlined />} onClick={() => openModal(record)}>
            配置
          </Button>
          <Popconfirm title="确定删除?" onConfirm={() => handleDelete(record.id)}>
            <Button size="small" danger icon={<DeleteOutlined />} />
          </Popconfirm>
        </Space>
      ),
    },
  ];

  return (
    <div style={{ padding: 24 }}>
      <Card
        title="数据源适配器管理"
        extra={
          <Space>
            <Button icon={<ReloadOutlined />} onClick={loadData}>刷新</Button>
            <Button type="primary" icon={<PlusOutlined />} onClick={() => openModal()}>
              新建适配器
            </Button>
          </Space>
        }
      >
        <Alert
          message="数据源适配器用于接入外部传感器数据，支持REST API、MQTT、OPC-UA、JDBC等多种方式"
          type="info"
          showIcon
          style={{ marginBottom: 16 }}
        />

        <Table
          dataSource={adapters}
          columns={columns}
          rowKey="id"
          loading={loading}
          pagination={{ pageSize: 10 }}
        />
      </Card>

      {/* 创建/编辑弹窗 */}
      <Modal
        title={editingAdapter ? '编辑适配器' : '新建适配器'}
        open={modalVisible}
        onCancel={() => setModalVisible(false)}
        onOk={handleSave}
        confirmLoading={saving}
        width={600}
      >
        <Form form={form} layout="vertical">
          <Form.Item name="adapterType" label="适配器类型" rules={[{ required: true }]}>
            <Select
              placeholder="选择适配器类型"
              onChange={setSelectedType}
              options={types.map(t => ({ value: t.type, label: `${t.name} - ${t.description}` }))}
            />
          </Form.Item>
          <Form.Item name="name" label="名称" rules={[{ required: true }]}>
            <Input placeholder="输入适配器名称" />
          </Form.Item>
          <Form.Item name="description" label="描述">
            <Input.TextArea rows={2} placeholder="描述信息" />
          </Form.Item>
          <Form.Item name="pollIntervalSeconds" label="采集间隔(秒)">
            <Input type="number" min={1} />
          </Form.Item>
          <Form.Item name="enabled" label="启用" valuePropName="checked">
            <Switch />
          </Form.Item>

          {/* 类型特定配置 */}
          {selectedType && (
            <Card size="small" title="连接配置" style={{ marginTop: 16 }}>
              {renderConfigForm()}
            </Card>
          )}
        </Form>
      </Modal>
    </div>
  );
};

export default AdapterManagePage;
