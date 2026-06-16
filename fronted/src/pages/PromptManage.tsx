import React, { useState, useEffect } from 'react'
import {
  Card,
  Button,
  Table,
  Space,
  Tag,
  Modal,
  Form,
  Input,
  Select,
  InputNumber,
  message,
  Popconfirm,
  Badge,
  Tooltip,
  Row,
  Col,
  Divider,
  Tabs,
  List,
  Progress,
  Statistic,
  Empty,
  Spin,
  Typography,
} from 'antd'
import {
  PlusOutlined,
  EditOutlined,
  DeleteOutlined,
  HistoryOutlined,
  CopyOutlined,
  PlayCircleOutlined,
  SwapOutlined,
  SettingOutlined,
  TagsOutlined,
  CodeOutlined,
  ExperimentOutlined,
} from '@ant-design/icons'
import {
  promptApi,
  PromptTemplate,
  PromptVersion,
  CreatePromptRequest,
  CreateVersionRequest,
  PromptDiff,
  DiffLine,
} from '@/services/promptApi'
import styles from './PromptManage.module.css'

const { TextArea } = Input
const { Text, Title, Paragraph } = Typography
const { TabPane } = Tabs

const PromptManage: React.FC = () => {
  // 状态
  const [prompts, setPrompts] = useState<PromptTemplate[]>([])
  const [loading, setLoading] = useState(false)
  const [total, setTotal] = useState(0)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(10)

  // 弹窗状态
  const [createModalVisible, setCreateModalVisible] = useState(false)
  const [editModalVisible, setEditModalVisible] = useState(false)
  const [versionModalVisible, setVersionModalVisible] = useState(false)
  const [compareModalVisible, setCompareModalVisible] = useState(false)
  const [renderModalVisible, setRenderModalVisible] = useState(false)
  const [trafficModalVisible, setTrafficModalVisible] = useState(false)

  // 当前操作的 Prompt
  const [currentPrompt, setCurrentPrompt] = useState<PromptTemplate | null>(null)
  const [versions, setVersions] = useState<PromptVersion[]>([])
  const [currentVersion, setCurrentVersion] = useState<PromptVersion | null>(null)

  // 版本对比
  const [compareV1, setCompareV1] = useState<string>('')
  const [compareV2, setCompareV2] = useState<string>('')
  const [diffResult, setDiffResult] = useState<PromptDiff | null>(null)

  // 渲染测试
  const [renderVariables, setRenderVariables] = useState<string>('{}')
  const [renderResult, setRenderResult] = useState<string>('')

  // 表单
  const [createForm] = Form.useForm()
  const [versionForm] = Form.useForm()
  const [trafficForm] = Form.useForm()

  // 加载列表
  const loadPrompts = async () => {
    setLoading(true)
    try {
      const result = await promptApi.list(page, pageSize)
      // 兼容后端返回格式：{ list, total } 或 { content, totalElements }
      setPrompts(result.list || result.content || [])
      setTotal(result.total || result.totalElements || 0)
    } catch (error: any) {
      message.error('加载失败: ' + error.message)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadPrompts()
  }, [page, pageSize])

  // 创建 Prompt
  const handleCreate = async () => {
    try {
      const values = await createForm.validateFields()
      const request: CreatePromptRequest = {
        ...values,
        variables: values.variables ? JSON.parse(values.variables) : undefined,
        fewShotExamples: values.fewShotExamples ? JSON.parse(values.fewShotExamples) : undefined,
        modelConfig: values.modelConfig ? JSON.parse(values.modelConfig) : undefined,
      }
      await promptApi.create(request)
      message.success('创建成功')
      setCreateModalVisible(false)
      createForm.resetFields()
      loadPrompts()
    } catch (error: any) {
      if (error.errorFields) return
      message.error('创建失败: ' + error.message)
    }
  }

  // 加载版本列表
  const loadVersions = async (prompt: PromptTemplate) => {
    setCurrentPrompt(prompt)
    try {
      const result = await promptApi.getVersions(prompt.id)
      setVersions(result || [])
      setVersionModalVisible(true)
    } catch (error: any) {
      message.error('加载版本失败: ' + error.message)
    }
  }

  // 创建新版本
  const handleCreateVersion = async () => {
    if (!currentPrompt) return
    try {
      const values = await versionForm.validateFields()
      const request: CreateVersionRequest = {
        ...values,
        variables: values.variables ? JSON.parse(values.variables) : undefined,
        fewShotExamples: values.fewShotExamples ? JSON.parse(values.fewShotExamples) : undefined,
        modelConfig: values.modelConfig ? JSON.parse(values.modelConfig) : undefined,
      }
      await promptApi.createVersion(currentPrompt.id, request)
      message.success('版本创建成功')
      versionForm.resetFields()
      loadVersions(currentPrompt)
    } catch (error: any) {
      if (error.errorFields) return
      message.error('创建版本失败: ' + error.message)
    }
  }

  // 设置默认版本
  const handleSetDefault = async (version: string) => {
    if (!currentPrompt) return
    try {
      await promptApi.setDefaultVersion(currentPrompt.id, version)
      message.success('已设置为默认版本')
      loadVersions(currentPrompt)
      loadPrompts()
    } catch (error: any) {
      message.error('设置失败: ' + error.message)
    }
  }

  // 版本对比
  const handleCompare = async () => {
    if (!currentPrompt || !compareV1 || !compareV2) {
      message.warning('请选择要对比的两个版本')
      return
    }
    try {
      const result = await promptApi.compareVersions(currentPrompt.id, compareV1, compareV2)
      setDiffResult(result)
    } catch (error: any) {
      message.error('对比失败: ' + error.message)
    }
  }

  // 渲染测试
  const handleRender = async () => {
    if (!currentPrompt) return
    try {
      const variables = JSON.parse(renderVariables)
      const result = await promptApi.render({
        templateId: currentPrompt.id,
        variables,
        includeSystemPrompt: true,
      })
      setRenderResult(result.renderedContent)
    } catch (error: any) {
      message.error('渲染失败: ' + error.message)
    }
  }

  // A/B 测试流量分配
  const handleUpdateTraffic = async () => {
    if (!currentPrompt) return
    try {
      const values = await trafficForm.validateFields()
      const percentages: Record<string, number> = {}
      versions.forEach(v => {
        const key = v.version.replace(/\./g, '_')
        percentages[v.version] = values[key] || 0
      })
      await promptApi.updateTraffic(currentPrompt.id, percentages)
      message.success('流量分配更新成功')
      setTrafficModalVisible(false)
    } catch (error: any) {
      if (error.errorFields) return
      message.error('更新失败: ' + error.message)
    }
  }

  // 复制 Prompt Key
  const copyPromptKey = (key: string) => {
    navigator.clipboard.writeText(key)
    message.success('已复制 Prompt Key')
  }

  // 表格列
  const columns = [
    {
      title: '名称',
      dataIndex: 'name',
      key: 'name',
      render: (name: string, record: PromptTemplate) => (
        <Space>
          <Text strong>{name}</Text>
          <Tooltip title="复制 Prompt Key">
            <Button
              type="text"
              size="small"
              icon={<CopyOutlined />}
              onClick={() => copyPromptKey(record.promptKey)}
            />
          </Tooltip>
        </Space>
      ),
    },
    {
      title: 'Prompt Key',
      dataIndex: 'promptKey',
      key: 'promptKey',
      render: (key: string) => <Text code>{key}</Text>,
    },
    {
      title: '描述',
      dataIndex: 'description',
      key: 'description',
      ellipsis: true,
    },
    {
      title: '当前版本',
      dataIndex: 'currentVersion',
      key: 'currentVersion',
      render: (version: string) => <Tag color="blue">{version}</Tag>,
    },
    {
      title: '版本数',
      dataIndex: 'versionCount',
      key: 'versionCount',
      render: (count: number) => <Badge count={count} showZero color="cyan" />,
    },
    {
      title: '分类',
      dataIndex: 'category',
      key: 'category',
      render: (category: string) => {
        const colorMap: Record<string, string> = {
          system: 'purple',
          user: 'green',
          template: 'orange',
        }
        return <Tag color={colorMap[category] || 'default'}>{category}</Tag>
      },
    },
    {
      title: '更新时间',
      dataIndex: 'updatedAt',
      key: 'updatedAt',
      render: (date: string) => new Date(date).toLocaleString(),
    },
    {
      title: '操作',
      key: 'action',
      render: (_: any, record: PromptTemplate) => (
        <Space size="small">
          <Tooltip title="版本管理">
            <Button
              type="link"
              size="small"
              icon={<HistoryOutlined />}
              onClick={() => loadVersions(record)}
            >
              版本
            </Button>
          </Tooltip>
          <Tooltip title="渲染测试">
            <Button
              type="link"
              size="small"
              icon={<PlayCircleOutlined />}
              onClick={() => {
                setCurrentPrompt(record)
                setRenderModalVisible(true)
              }}
            >
              测试
            </Button>
          </Tooltip>
          <Tooltip title="A/B测试">
            <Button
              type="link"
              size="small"
              icon={<ExperimentOutlined />}
              onClick={async () => {
                setCurrentPrompt(record)
                const result = await promptApi.getVersions(record.id)
                setVersions(result || [])
                const initialValues: Record<string, number> = {}
                result.forEach(v => {
                  initialValues[v.version.replace(/\./g, '_')] = v.trafficPercentage || 0
                })
                trafficForm.setFieldsValue(initialValues)
                setTrafficModalVisible(true)
              }}
            >
              流量
            </Button>
          </Tooltip>
        </Space>
      ),
    },
  ]

  // Diff 渲染组件
  const DiffView: React.FC<{ lines: DiffLine[] }> = ({ lines }) => (
    <div className={styles.diffView}>
      {lines.map((line, index) => (
        <div
          key={index}
          className={`${styles.diffLine} ${
            line.type === 'added'
              ? styles.diffAdded
              : line.type === 'removed'
              ? styles.diffRemoved
              : styles.diffUnchanged
          }`}
        >
          <span className={styles.lineNumber}>
            {line.lineNumber1 || ''}
            {line.type === 'added' && '+'}
            {line.type === 'removed' && '-'}
          </span>
          <span className={styles.lineContent}>{line.content}</span>
        </div>
      ))}
    </div>
  )

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div>
          <Title level={3} style={{ margin: 0 }}>
            <TagsOutlined style={{ marginRight: 8 }} />
            Prompt 管理
          </Title>
          <Text type="secondary">管理 Prompt 模板，支持版本控制、A/B 测试</Text>
        </div>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          onClick={() => setCreateModalVisible(true)}
        >
          新建 Prompt
        </Button>
      </div>

      <Card>
        <Table
          columns={columns}
          dataSource={prompts}
          rowKey="id"
          loading={loading}
          pagination={{
            current: page + 1,
            pageSize,
            total,
            onChange: (p, ps) => {
              setPage(p - 1)
              setPageSize(ps)
            },
            showSizeChanger: true,
            showQuickJumper: true,
            showTotal: (t) => `共 ${t} 条`,
          }}
        />
      </Card>

      {/* 创建 Prompt 弹窗 */}
      <Modal
        title="新建 Prompt"
        open={createModalVisible}
        onOk={handleCreate}
        onCancel={() => {
          setCreateModalVisible(false)
          createForm.resetFields()
        }}
        width={700}
        okText="创建"
      >
        <Form form={createForm} layout="vertical">
          <Row gutter={16}>
            <Col span={12}>
              <Form.Item
                name="name"
                label="名称"
                rules={[{ required: true, message: '请输入名称' }]}
              >
                <Input placeholder="Prompt 名称" />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item
                name="promptKey"
                label="Prompt Key"
                rules={[{ required: true, message: '请输入 Prompt Key' }]}
              >
                <Input placeholder="唯一标识符，如: chat_summary_v1" />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item name="description" label="描述">
            <Input placeholder="Prompt 描述说明" />
          </Form.Item>
          <Row gutter={16}>
            <Col span={12}>
              <Form.Item name="category" label="分类" initialValue="user">
                <Select>
                  <Select.Option value="system">系统</Select.Option>
                  <Select.Option value="user">用户</Select.Option>
                  <Select.Option value="template">模板</Select.Option>
                </Select>
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="appId" label="关联应用">
                <Input placeholder="应用 ID（可选）" />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item
            name="content"
            label="Prompt 内容"
            rules={[{ required: true, message: '请输入 Prompt 内容' }]}
          >
            <TextArea
              rows={6}
              placeholder="输入 Prompt 模板，支持变量 {{variable_name}}"
            />
          </Form.Item>
          <Form.Item name="systemPrompt" label="系统提示词">
            <TextArea
              rows={3}
              placeholder="系统提示词（可选）"
            />
          </Form.Item>
          <Form.Item
            name="variables"
            label="变量定义 (JSON)"
            extra={'定义变量及其默认值，如: {"name": "用户", "language": "中文"}'}
          >
            <TextArea
              rows={2}
              placeholder='{"variable_name": "default_value"}'
            />
          </Form.Item>
          <Form.Item name="changeLog" label="变更说明" initialValue="Initial version">
            <Input placeholder="描述本次变更" />
          </Form.Item>
        </Form>
      </Modal>

      {/* 版本管理弹窗 */}
      <Modal
        title={`版本管理 - ${currentPrompt?.name}`}
        open={versionModalVisible}
        onCancel={() => {
          setVersionModalVisible(false)
          setCurrentPrompt(null)
          setVersions([])
          setCompareV1('')
          setCompareV2('')
          setDiffResult(null)
        }}
        footer={null}
        width={900}
      >
        <Tabs defaultActiveKey="list">
          <TabPane tab="版本列表" key="list">
            <List
              dataSource={versions}
              renderItem={(version) => (
                <List.Item
                  actions={[
                    version.isDefault ? (
                      <Tag color="green">默认</Tag>
                    ) : (
                      <Button
                        type="link"
                        size="small"
                        onClick={() => handleSetDefault(version.version)}
                      >
                        设为默认
                      </Button>
                    ),
                    <Button
                      type="link"
                      size="small"
                      onClick={() => {
                        setCompareV1(version.version)
                      }}
                    >
                      对比
                    </Button>,
                  ]}
                >
                  <List.Item.Meta
                    avatar={
                      <Badge
                        color={version.isDefault ? 'green' : 'blue'}
                        style={{ marginTop: 8 }}
                      />
                    }
                    title={
                      <Space>
                        <Text strong>v{version.version}</Text>
                        {version.trafficPercentage > 0 && (
                          <Tag color="orange">{version.trafficPercentage}% 流量</Tag>
                        )}
                      </Space>
                    }
                    description={
                      <Space direction="vertical" size={0}>
                        <Text type="secondary">{version.changeLog}</Text>
                        <Text type="secondary" style={{ fontSize: 12 }}>
                          {new Date(version.createdAt).toLocaleString()}
                        </Text>
                      </Space>
                    }
                  />
                </List.Item>
              )}
            />
            <Divider />
            <Button
              type="dashed"
              block
              icon={<PlusOutlined />}
              onClick={() => {
                setCurrentVersion(null)
                versionForm.resetFields()
              }}
            >
              创建新版本
            </Button>
            <Form form={versionForm} layout="vertical" style={{ marginTop: 16 }}>
              <Form.Item
                name="content"
                label="Prompt 内容"
                rules={[{ required: true, message: '请输入 Prompt 内容' }]}
              >
                <TextArea
                  rows={4}
                  placeholder="输入新版本的 Prompt 内容"
                />
              </Form.Item>
              <Row gutter={16}>
                <Col span={12}>
                  <Form.Item name="changeLog" label="变更说明">
                    <Input placeholder="描述本次变更" />
                  </Form.Item>
                </Col>
                <Col span={12}>
                  <Form.Item name="setAsDefault" label="设置" valuePropName="checked">
                    <Select defaultValue={false}>
                      <Select.Option value={false}>不设为默认</Select.Option>
                      <Select.Option value={true}>设为默认版本</Select.Option>
                    </Select>
                  </Form.Item>
                </Col>
              </Row>
              <Form.Item>
                <Button type="primary" onClick={handleCreateVersion}>
                  创建版本
                </Button>
              </Form.Item>
            </Form>
          </TabPane>
          <TabPane tab="版本对比" key="compare">
            <Space style={{ marginBottom: 16 }}>
              <Select
                style={{ width: 150 }}
                placeholder="选择版本1"
                value={compareV1}
                onChange={setCompareV1}
              >
                {versions.map((v) => (
                  <Select.Option key={v.version} value={v.version}>
                    v{v.version}
                  </Select.Option>
                ))}
              </Select>
              <Text>对比</Text>
              <Select
                style={{ width: 150 }}
                placeholder="选择版本2"
                value={compareV2}
                onChange={setCompareV2}
              >
                {versions.map((v) => (
                  <Select.Option key={v.version} value={v.version}>
                    v{v.version}
                  </Select.Option>
                ))}
              </Select>
              <Button type="primary" onClick={handleCompare}>
                对比
              </Button>
            </Space>
            {diffResult && (
              <div>
                <Card title="Prompt 内容对比" size="small">
                  <DiffView lines={diffResult.contentDiff} />
                </Card>
                {diffResult.systemPromptDiff && diffResult.systemPromptDiff.length > 0 && (
                  <Card title="系统提示词对比" size="small" style={{ marginTop: 16 }}>
                    <DiffView lines={diffResult.systemPromptDiff} />
                  </Card>
                )}
              </div>
            )}
          </TabPane>
        </Tabs>
      </Modal>

      {/* 渲染测试弹窗 */}
      <Modal
        title={`渲染测试 - ${currentPrompt?.name}`}
        open={renderModalVisible}
        onCancel={() => {
          setRenderModalVisible(false)
          setRenderResult('')
          setRenderVariables('{}')
        }}
        onOk={handleRender}
        okText="渲染"
        width={700}
      >
        <Form layout="vertical">
          <Form.Item label="变量值 (JSON)">
            <TextArea
              rows={4}
              value={renderVariables}
              onChange={(e) => setRenderVariables(e.target.value)}
              placeholder='{"name": "张三", "topic": "AI"}'
            />
          </Form.Item>
          {renderResult && (
            <Form.Item label="渲染结果">
              <Card size="small" style={{ backgroundColor: '#f5f5f5' }}>
                <pre style={{ whiteSpace: 'pre-wrap', margin: 0 }}>{renderResult}</pre>
              </Card>
            </Form.Item>
          )}
        </Form>
      </Modal>

      {/* A/B 测试流量分配弹窗 */}
      <Modal
        title={`流量分配 - ${currentPrompt?.name}`}
        open={trafficModalVisible}
        onCancel={() => setTrafficModalVisible(false)}
        onOk={handleUpdateTraffic}
        okText="更新"
      >
        <Alert
          message="流量分配说明"
          description="各版本流量百分比之和应为 100%。设置为 0% 的版本将不会分配流量。"
          type="info"
          showIcon
          style={{ marginBottom: 16 }}
        />
        <Form form={trafficForm} layout="vertical">
          {versions.map((v) => (
            <Form.Item
              key={v.version}
              name={v.version.replace(/\./g, '_')}
              label={`v${v.version} ${v.isDefault ? '(默认)' : ''}`}
            >
              <InputNumber
                min={0}
                max={100}
                addonAfter="%"
                style={{ width: '100%' }}
              />
            </Form.Item>
          ))}
        </Form>
      </Modal>
    </div>
  )
}

// Alert 组件
const Alert: React.FC<{
  message: string
  description: string
  type: 'info' | 'success' | 'warning' | 'error'
  showIcon?: boolean
  style?: React.CSSProperties
}> = ({ message, description, type, showIcon, style }) => {
  const colorMap = {
    info: '#1890ff',
    success: '#52c41a',
    warning: '#faad14',
    error: '#ff4d4f',
  }
  const bgColorMap = {
    info: '#e6f7ff',
    success: '#f6ffed',
    warning: '#fffbe6',
    error: '#fff2f0',
  }
  return (
    <div
      style={{
        padding: '8px 15px',
        borderRadius: 4,
        backgroundColor: bgColorMap[type],
        borderLeft: `4px solid ${colorMap[type]}`,
        ...style,
      }}
    >
      <Text strong>{message}</Text>
      <br />
      <Text type="secondary">{description}</Text>
    </div>
  )
}

export default PromptManage
