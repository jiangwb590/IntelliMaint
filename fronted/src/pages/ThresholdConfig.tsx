import React, { useState, useEffect } from 'react'
import {
  Card,
  Table,
  Button,
  Modal,
  Form,
  Input,
  InputNumber,
  message,
  Space,
  Alert,
  Typography,
  Tabs,
  Divider,
  Collapse,
  Popconfirm,
  Select,
} from 'antd'
import { EditOutlined, ReloadOutlined, SettingOutlined, SafetyCertificateOutlined, PlusOutlined, DeleteOutlined, ExclamationCircleOutlined } from '@ant-design/icons'
import { faultCaseApi, DiagnosisThresholdConfig } from '@/services/faultCaseApi'
import { predictionApi, PredictionThresholdConfig } from '@/services/predictionApi'
import { useEquipmentTypeOptions } from '@/hooks/useEquipmentTypeOptions'

const { Title, Text } = Typography

// ── 百分比格式化工具 ────────────────────────────────────────────
const toPercent = (val: number) => `${Math.round(val * 100)}%`

// ── 预测阈值各字段的默认值提示 ──────────────────────────────────
const PREDICTION_DEFAULTS: Record<string, number> = {
  riskCriticalThreshold: 70,
  riskHighThreshold: 50,
  riskMediumThreshold: 30,
  faultWeight: 0.7,
  anomalyWeight: 0.3,
  nearThresholdScore: 15,
  risingTrendScore: 10,
  distanceRatioThreshold: 0.2,
  distanceRatioScore: 10,
  overLimitScore: 25,
  histFaultCountThreshold: 3,
  histFaultScore: 10,
  recentFaultMultiplier: 5,
  healthScoreThreshold: 70,
  healthScorePenaltyMultiplier: 0.3,
  vibrationFaultThreshold: 5.0,
  temperatureFaultThreshold: 70,
  currentFaultThreshold: 15,
  faultTypeProbThreshold: 30,
  baseLifetimeHours: 10000,
  zscoreHighThreshold: 3,
  zscoreHighScore: 30,
  zscoreMediumThreshold: 2,
  zscoreMediumScore: 15,
  nearThresholdAnomalyScore: 10,
  nearThresholdRatio: 0.1,
  trendRisingThreshold: 0.01,
  trendFallingThreshold: -0.01,
  featureLookbackHours: 24,
}

// ── 预测阈值表单字段定义（按分组） ──────────────────────────────
interface FieldDef {
  key: keyof PredictionThresholdConfig
  label: string
  min?: number
  max?: number
  step?: number
  isPercent?: boolean
  isInteger?: boolean
}

const GROUP_RISK: FieldDef[] = [
  { key: 'riskCriticalThreshold', label: '严重风险阈值', min: 0, max: 100, step: 5 },
  { key: 'riskHighThreshold', label: '高风险阈值', min: 0, max: 100, step: 5 },
  { key: 'riskMediumThreshold', label: '中风险阈值', min: 0, max: 100, step: 5 },
  { key: 'faultWeight', label: '故障概率权重', min: 0, max: 1, step: 0.05, isPercent: true },
  { key: 'anomalyWeight', label: '异常分数权重', min: 0, max: 1, step: 0.05, isPercent: true },
]

const GROUP_RULE: FieldDef[] = [
  { key: 'nearThresholdScore', label: '接近阈值加分', min: 0, max: 100, step: 5 },
  { key: 'risingTrendScore', label: '上升趋势加分', min: 0, max: 100, step: 5 },
  { key: 'distanceRatioThreshold', label: '距离比率阈值', min: 0, max: 1, step: 0.05 },
  { key: 'distanceRatioScore', label: '距离比率加分', min: 0, max: 100, step: 5 },
  { key: 'overLimitScore', label: '超限加分', min: 0, max: 100, step: 5 },
]

const GROUP_HISTORY: FieldDef[] = [
  { key: 'histFaultCountThreshold', label: '历史故障次数阈值', min: 0, max: 100, step: 1, isInteger: true },
  { key: 'histFaultScore', label: '历史故障加分', min: 0, max: 100, step: 5 },
  { key: 'recentFaultMultiplier', label: '近期故障乘数', min: 0, max: 20, step: 1 },
  { key: 'healthScoreThreshold', label: '健康评分阈值', min: 0, max: 100, step: 5 },
  { key: 'healthScorePenaltyMultiplier', label: '健康评分惩罚乘数', min: 0, max: 1, step: 0.05 },
]

const GROUP_FAULT_TYPE: FieldDef[] = [
  { key: 'vibrationFaultThreshold', label: '振动故障阈值', min: 0, step: 0.5 },
  { key: 'temperatureFaultThreshold', label: '温度故障阈值', min: 0, step: 5 },
  { key: 'currentFaultThreshold', label: '电流故障阈值', min: 0, step: 1 },
  { key: 'faultTypeProbThreshold', label: '故障类型概率阈值', min: 0, max: 100, step: 5 },
  { key: 'baseLifetimeHours', label: '基础寿命小时数', min: 0, max: 100000, step: 1000, isInteger: true },
]

const GROUP_ANOMALY: FieldDef[] = [
  { key: 'zscoreHighThreshold', label: 'Z-score高阈值', min: 0, max: 10, step: 0.5 },
  { key: 'zscoreHighScore', label: 'Z-score高加分', min: 0, max: 100, step: 5 },
  { key: 'zscoreMediumThreshold', label: 'Z-score中阈值', min: 0, max: 10, step: 0.5 },
  { key: 'zscoreMediumScore', label: 'Z-score中加分', min: 0, max: 100, step: 5 },
  { key: 'nearThresholdAnomalyScore', label: '接近阈值异常加分', min: 0, max: 100, step: 5 },
]

const GROUP_FEATURE: FieldDef[] = [
  { key: 'nearThresholdRatio', label: '接近阈值比率', min: 0, max: 1, step: 0.05 },
  { key: 'trendRisingThreshold', label: '上升趋势阈值', min: 0, max: 1, step: 0.005 },
  { key: 'trendFallingThreshold', label: '下降趋势阈值', min: -1, max: 0, step: 0.005 },
  { key: 'featureLookbackHours', label: '特征回溯小时数', min: 1, max: 168, step: 1, isInteger: true },
]

const ALL_GROUPS: { key: string; label: string; fields: FieldDef[] }[] = [
  { key: 'risk', label: '风险等级边界', fields: GROUP_RISK },
  { key: 'rule', label: '规则引擎评分', fields: GROUP_RULE },
  { key: 'history', label: '历史与健康因素', fields: GROUP_HISTORY },
  { key: 'faultType', label: '故障类型推断 & 剩余寿命', fields: GROUP_FAULT_TYPE },
  { key: 'anomaly', label: '异常检测', fields: GROUP_ANOMALY },
  { key: 'feature', label: '特征工程', fields: GROUP_FEATURE },
]

// ── 渲染单个字段 ──────────────────────────────────────────────────
const renderField = (def: FieldDef) => (
  <Form.Item key={def.key} name={def.key} label={def.label}>
    <InputNumber
      min={def.min}
      max={def.max}
      step={def.step ?? 1}
      style={{ width: '100%' }}
      placeholder={`默认: ${PREDICTION_DEFAULTS[def.key] ?? ''}`}
    />
  </Form.Item>
)

// ══════════════════════════════════════════════════════════════════
// 诊断阈值 Tab
// ══════════════════════════════════════════════════════════════════
const DiagnosisThresholdTab: React.FC = () => {
  const [configs, setConfigs] = useState<DiagnosisThresholdConfig[]>([])
  const [loading, setLoading] = useState(false)
  const [modalVisible, setModalVisible] = useState(false)
  const [editingConfig, setEditingConfig] = useState<DiagnosisThresholdConfig | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [form] = Form.useForm()

  useEffect(() => { loadConfigs() }, [])

  const loadConfigs = async () => {
    setLoading(true)
    try {
      const data = await faultCaseApi.getThresholdConfigs()
      setConfigs(data)
    } catch {
      message.error('加载诊断阈值配置失败')
    } finally {
      setLoading(false)
    }
  }

  const handleEdit = (record: DiagnosisThresholdConfig) => {
    setEditingConfig(record)
    form.setFieldsValue({
      autoExecuteThreshold: record.autoExecuteThreshold,
      humanApprovalThreshold: record.humanApprovalThreshold,
      description: record.description ?? '',
    })
    setModalVisible(true)
  }

  const handleCancel = () => {
    setModalVisible(false)
    setEditingConfig(null)
    form.resetFields()
  }

  const handleSubmit = async () => {
    try {
      const values = await form.validateFields()
      if (!editingConfig) return
      setSubmitting(true)
      await faultCaseApi.updateThresholdConfig(editingConfig.faultType, {
        autoExecuteThreshold: values.autoExecuteThreshold,
        humanApprovalThreshold: values.humanApprovalThreshold,
        description: values.description,
      })
      message.success('阈值配置更新成功')
      setModalVisible(false)
      setEditingConfig(null)
      form.resetFields()
      loadConfigs()
    } catch (err: any) {
      if (err?.errorFields) return
      message.error('保存失败，请稍后重试')
    } finally {
      setSubmitting(false)
    }
  }

  const autoVal = Form.useWatch('autoExecuteThreshold', form)
  const humanVal = Form.useWatch('humanApprovalThreshold', form)

  const columns = [
    { title: '故障类型', dataIndex: 'faultType', key: 'faultType', render: (t: string) => <Text strong>{t}</Text> },
    { title: '自动执行阈值', dataIndex: 'autoExecuteThreshold', key: 'autoExecuteThreshold', render: (v: number) => <Text style={{ color: '#52c41a', fontWeight: 600, fontSize: 15 }}>{toPercent(v)}</Text> },
    { title: '人工审批阈值', dataIndex: 'humanApprovalThreshold', key: 'humanApprovalThreshold', render: (v: number) => <Text style={{ color: '#fa8c16', fontWeight: 600, fontSize: 15 }}>{toPercent(v)}</Text> },
    { title: '说明', dataIndex: 'description', key: 'description', render: (t?: string) => t ? <Text type="secondary">{t}</Text> : <Text type="secondary">—</Text> },
    { title: '操作', key: 'action', render: (_: any, record: DiagnosisThresholdConfig) => <Button type="link" icon={<EditOutlined />} onClick={() => handleEdit(record)}>编辑</Button> },
  ]

  return (
    <>
      <Alert type="info" showIcon style={{ marginBottom: 16 }}
        message="诊断阈值说明"
        description={
          <ul style={{ margin: '4px 0 0', paddingLeft: 20 }}>
            <li>置信度 ≥ 自动执行阈值 → 自动执行 SOP</li>
            <li>人工审批阈值 ≤ 置信度 &lt; 自动执行阈值 → 人工审批</li>
            <li>置信度 &lt; 人工审批阈值 → 触发复诊</li>
          </ul>
        }
      />
      <Card title="诊断阈值配置列表" extra={<Button icon={<ReloadOutlined />} onClick={loadConfigs} loading={loading}>刷新</Button>}>
        <Table<DiagnosisThresholdConfig> columns={columns} dataSource={configs} rowKey="id" loading={loading} pagination={{ pageSize: 10, showSizeChanger: false }} />
      </Card>
      <Modal
        title={<Space><EditOutlined />{`编辑阈值 — ${editingConfig?.faultType ?? ''}`}</Space>}
        open={modalVisible} onOk={handleSubmit} onCancel={handleCancel} okText="保存" cancelText="取消" confirmLoading={submitting} width={500} destroyOnClose
      >
        <Form form={form} layout="vertical" style={{ marginTop: 16 }}>
          <Form.Item name="autoExecuteThreshold" label="自动执行阈值" rules={[
            { required: true, message: '请输入自动执行阈值' },
            { validator(_, value) { if (value == null) return Promise.resolve(); if (humanVal != null && value <= humanVal) return Promise.reject(new Error('必须大于人工审批阈值')); return Promise.resolve() } },
          ]}>
            <InputNumber min={0} max={1} step={0.05} style={{ width: '100%' }}
              formatter={(v) => v != null ? `${Math.round(Number(v) * 100)}%` : ''}
              parser={(v) => { const n = parseFloat((v ?? '').replace('%', '')); return (isNaN(n) ? 0 : parseFloat((n / 100).toFixed(4))) as unknown as 0 | 1 }}
              placeholder="例如：0.80 → 80%"
            />
          </Form.Item>
          <Form.Item name="humanApprovalThreshold" label="人工审批阈值" rules={[
            { required: true, message: '请输入人工审批阈值' },
            { validator(_, value) { if (value == null) return Promise.resolve(); if (autoVal != null && value >= autoVal) return Promise.reject(new Error('必须小于自动执行阈值')); return Promise.resolve() } },
          ]}>
            <InputNumber min={0} max={1} step={0.05} style={{ width: '100%' }}
              formatter={(v) => v != null ? `${Math.round(Number(v) * 100)}%` : ''}
              parser={(v) => { const n = parseFloat((v ?? '').replace('%', '')); return (isNaN(n) ? 0 : parseFloat((n / 100).toFixed(4))) as unknown as 0 | 1 }}
              placeholder="例如：0.60 → 60%"
            />
          </Form.Item>
          <Form.Item name="description" label="说明">
            <Input.TextArea rows={3} placeholder="请输入阈值说明（选填）" maxLength={200} showCount />
          </Form.Item>
          {autoVal != null && humanVal != null && autoVal > humanVal && (
            <Alert type="success" showIcon style={{ marginTop: 4 }} message="当前阈值预览"
              description={
                <ul style={{ margin: '4px 0 0', paddingLeft: 20 }}>
                  <li>置信度 ≥ <Text strong style={{ color: '#52c41a' }}>{toPercent(autoVal)}</Text>：自动执行 SOP</li>
                  <li><Text strong style={{ color: '#fa8c16' }}>{toPercent(humanVal)}</Text> ≤ 置信度 &lt; <Text strong style={{ color: '#52c41a' }}>{toPercent(autoVal)}</Text>：人工审批</li>
                  <li>置信度 &lt; <Text strong style={{ color: '#ff4d4f' }}>{toPercent(humanVal)}</Text>：触发复诊</li>
                </ul>
              }
            />
          )}
        </Form>
      </Modal>
    </>
  )
}

// ══════════════════════════════════════════════════════════════════
// 预测阈值 Tab
// ══════════════════════════════════════════════════════════════════
const PredictionThresholdTab: React.FC = () => {
  const { options: equipmentTypeOptions } = useEquipmentTypeOptions()
  const [configs, setConfigs] = useState<PredictionThresholdConfig[]>([])
  const [loading, setLoading] = useState(false)
  const [modalVisible, setModalVisible] = useState(false)
  const [createModalVisible, setCreateModalVisible] = useState(false)
  const [editingConfig, setEditingConfig] = useState<PredictionThresholdConfig | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [form] = Form.useForm()
  const [createForm] = Form.useForm()

  useEffect(() => { loadConfigs() }, [])

  const loadConfigs = async () => {
    setLoading(true)
    try {
      const data = await predictionApi.getPredictionThresholdConfigs()
      setConfigs(Array.isArray(data) ? data : [])
    } catch {
      message.error('加载预测阈值配置失败')
    } finally {
      setLoading(false)
    }
  }

  const handleEdit = async (record: PredictionThresholdConfig) => {
    setEditingConfig(record)
    // 将当前DB值填入表单（null字段不填，显示placeholder默认值）
    const formValues: Record<string, any> = {}
    for (const group of ALL_GROUPS) {
      for (const field of group.fields) {
        const val = (record as any)[field.key]
        if (val != null) formValues[field.key] = val
      }
    }
    formValues.description = record.description ?? ''
    form.setFieldsValue(formValues)
    setModalVisible(true)
  }

  const handleCancel = () => {
    setModalVisible(false)
    setEditingConfig(null)
    form.resetFields()
  }

  const handleSubmit = async () => {
    try {
      const values = await form.validateFields()
      if (!editingConfig) return
      setSubmitting(true)

      // 只提交非undefined的字段
      const updateData: Record<string, any> = {}
      for (const group of ALL_GROUPS) {
        for (const field of group.fields) {
          if (values[field.key] !== undefined && values[field.key] !== '') {
            updateData[field.key] = values[field.key]
          }
        }
      }
      if (values.description !== undefined) updateData.description = values.description

      await predictionApi.updatePredictionThresholdConfig(editingConfig.equipmentType, updateData)
      message.success('预测阈值配置更新成功')
      setModalVisible(false)
      setEditingConfig(null)
      form.resetFields()
      loadConfigs()
    } catch (err: any) {
      if (err?.errorFields) return
      message.error('保存失败，请稍后重试')
    } finally {
      setSubmitting(false)
    }
  }

  // ── 新增 ──────────────────────────────────────────────────
  const handleCreate = () => {
    createForm.resetFields()
    setCreateModalVisible(true)
  }

  const handleCreateCancel = () => {
    setCreateModalVisible(false)
    createForm.resetFields()
  }

  const handleCreateSubmit = async () => {
    try {
      const values = await createForm.validateFields()
      setSubmitting(true)

      const createData: Record<string, any> = { equipmentType: values.equipmentType }
      for (const group of ALL_GROUPS) {
        for (const field of group.fields) {
          if (values[field.key] !== undefined && values[field.key] !== '') {
            createData[field.key] = values[field.key]
          }
        }
      }
      if (values.description) createData.description = values.description

      await predictionApi.createPredictionThresholdConfig(createData as any)
      message.success('预测阈值配置创建成功')
      setCreateModalVisible(false)
      createForm.resetFields()
      loadConfigs()
    } catch (err: any) {
      if (err?.errorFields) return
      const msg = err?.response?.data?.message || err?.message || '创建失败，请稍后重试'
      message.error(msg)
    } finally {
      setSubmitting(false)
    }
  }

  // ── 删除 ──────────────────────────────────────────────────
  const handleDelete = async (record: PredictionThresholdConfig) => {
    try {
      await predictionApi.deletePredictionThresholdConfig(record.equipmentType)
      message.success('删除成功')
      loadConfigs()
    } catch (err: any) {
      const msg = err?.response?.data?.message || '删除失败'
      message.error(msg)
    }
  }

  // 预测阈值表格 - 汇总展示关键阈值
  const columns = [
    { title: '设备类型', dataIndex: 'equipmentType', key: 'equipmentType', render: (t: string) => <Text strong>{t}</Text> },
    {
      title: '严重/高/中风险阈值',
      key: 'riskThresholds',
      render: (_: any, record: PredictionThresholdConfig) => (
        <Space size="small">
          <Tag color="red">{record.riskCriticalThreshold ?? PREDICTION_DEFAULTS.riskCriticalThreshold}</Tag>
          <Tag color="orange">{record.riskHighThreshold ?? PREDICTION_DEFAULTS.riskHighThreshold}</Tag>
          <Tag color="gold">{record.riskMediumThreshold ?? PREDICTION_DEFAULTS.riskMediumThreshold}</Tag>
        </Space>
      ),
    },
    {
      title: '故障/异常权重',
      key: 'weights',
      render: (_: any, record: PredictionThresholdConfig) => (
        <Text>{record.faultWeight ?? PREDICTION_DEFAULTS.faultWeight} / {record.anomalyWeight ?? PREDICTION_DEFAULTS.anomalyWeight}</Text>
      ),
    },
    { title: '说明', dataIndex: 'description', key: 'description', render: (t?: string) => t ? <Text type="secondary">{t}</Text> : <Text type="secondary">—</Text> },
    {
      title: '操作',
      key: 'action',
      render: (_: any, record: PredictionThresholdConfig) => (
        <Space>
          <Button type="link" icon={<EditOutlined />} onClick={() => handleEdit(record)}>编辑</Button>
          {record.equipmentType !== 'DEFAULT' && (
            <Popconfirm
              title="确认删除"
              description={`确定删除设备类型「${record.equipmentType}」的阈值配置吗？`}
              onConfirm={() => handleDelete(record)}
              okText="删除"
              cancelText="取消"
              okButtonProps={{ danger: true }}
            >
              <Button type="link" danger icon={<DeleteOutlined />}>删除</Button>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ]

  const collapseItems = ALL_GROUPS.map(group => ({
    key: group.key,
    label: <Text strong>{group.label}</Text>,
    children: (
      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0 24px' }}>
        {group.fields.map(renderField)}
      </div>
    ),
  }))

  return (
    <>
      <Alert type="info" showIcon style={{ marginBottom: 16 }}
        message="预测阈值说明"
        description="空值字段使用系统默认值。修改后下次预测时生效。风险阈值需满足：严重 > 高 > 中 > 0，权重之和建议为 1.0。"
      />
      <Card title="预测阈值配置列表" extra={
        <Space>
          <Button type="primary" icon={<PlusOutlined />} onClick={handleCreate}>新增</Button>
          <Button icon={<ReloadOutlined />} onClick={loadConfigs} loading={loading}>刷新</Button>
        </Space>
      }>
        <Table<PredictionThresholdConfig> columns={columns} dataSource={configs} rowKey="id" loading={loading} pagination={{ pageSize: 10, showSizeChanger: false }} />
      </Card>

      {/* 编辑 Modal */}
      <Modal
        title={<Space><EditOutlined />{`编辑预测阈值 — ${editingConfig?.equipmentType ?? ''}`}</Space>}
        open={modalVisible} onOk={handleSubmit} onCancel={handleCancel} okText="保存" cancelText="取消" confirmLoading={submitting} width={720} destroyOnClose
      >
        <div style={{ marginTop: 16, maxHeight: '65vh', overflowY: 'auto' }}>
          <Collapse items={collapseItems} defaultActiveKey={['risk']} />
          <Divider />
          <Form form={form} layout="vertical">
            <Form.Item name="description" label="说明" style={{ marginBottom: 0 }}>
              <Input.TextArea rows={2} placeholder="请输入阈值说明（选填）" maxLength={200} showCount />
            </Form.Item>
          </Form>
        </div>
      </Modal>

      {/* 新增 Modal */}
      <Modal
        title={<Space><PlusOutlined />新增预测阈值配置</Space>}
        open={createModalVisible} onOk={handleCreateSubmit} onCancel={handleCreateCancel} okText="创建" cancelText="取消" confirmLoading={submitting} width={720} destroyOnClose
      >
        <div style={{ marginTop: 16, maxHeight: '65vh', overflowY: 'auto' }}>
          <Form form={createForm} layout="vertical">
            <Form.Item name="equipmentType" label="设备类型" rules={[
              { required: true, message: '请选择设备类型' },
            ]}>
              <Select placeholder="请选择设备类型" options={equipmentTypeOptions} showSearch optionFilterProp="label" allowClear />
            </Form.Item>
          </Form>
          <Divider style={{ margin: '12px 0' }} />
          <Text type="secondary" style={{ display: 'block', marginBottom: 12 }}>
            以下阈值字段均为选填，空值将使用系统默认值
          </Text>
          <Form form={createForm} layout="vertical">
            <Collapse items={collapseItems} defaultActiveKey={[]} />
            <Divider />
            <Form.Item name="description" label="说明" style={{ marginBottom: 0 }}>
              <Input.TextArea rows={2} placeholder="请输入阈值说明（选填）" maxLength={200} showCount />
            </Form.Item>
          </Form>
        </div>
      </Modal>
    </>
  )
}

// ══════════════════════════════════════════════════════════════════
// 主页面
// ══════════════════════════════════════════════════════════════════
import { Tag } from 'antd'

const ThresholdConfig: React.FC = () => {
  const [activeTab, setActiveTab] = useState<string>('diagnosis')

  const tabItems = [
    {
      key: 'diagnosis',
      label: (<span><SafetyCertificateOutlined /> 诊断阈值</span>),
      children: <DiagnosisThresholdTab />,
    },
    {
      key: 'prediction',
      label: (<span><SettingOutlined /> 预测阈值</span>),
      children: <PredictionThresholdTab />,
    },
  ]

  return (
    <div style={{ padding: 24 }}>
      <div style={{ marginBottom: 16 }}>
        <Title level={4} style={{ marginBottom: 4 }}>阈值配置</Title>
        <Text type="secondary">配置诊断决策阈值与预测性维护评分阈值</Text>
      </div>
      <Tabs activeKey={activeTab} onChange={setActiveTab} items={tabItems} />
    </div>
  )
}

export default ThresholdConfig
