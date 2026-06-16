import React, { useState, useEffect } from 'react'
import {
  Card,
  Button,
  Row,
  Col,
  Input,
  Select,
  message,
  Spin,
  Tag,
  Space,
  Divider,
  Typography,
  Tabs,
  Form,
  InputNumber,
  Collapse,
  Empty,
  Alert,
  Tooltip,
  Badge,
  Modal,
  Table,
  Popconfirm,
  Timeline,
  Drawer,
  Avatar,
  Progress,
  Dropdown,
} from 'antd'
import {
  PlayCircleOutlined,
  PlusOutlined,
  DeleteOutlined,
  RobotOutlined,
  SwapOutlined,
  ThunderboltOutlined,
  SyncOutlined,
  SettingOutlined,
  SaveOutlined,
  CloudUploadOutlined,
  CloudDownloadOutlined,
  ApiOutlined,
  HistoryOutlined,
  EditOutlined,
  CopyOutlined,
  CheckOutlined,
  CheckCircleOutlined,
  ClockCircleOutlined,
  ExclamationCircleOutlined,
  MenuOutlined,
  BulbOutlined,
  FileTextOutlined,
  CodeOutlined,
  CustomerServiceOutlined,
  AppstoreAddOutlined,
  ArrowRightOutlined,
  HolderOutlined,
} from '@ant-design/icons'
import type { MenuProps } from 'antd'
import { multiAgentApi, AgentDefinition, MultiAgentOrchestration, OrchestrationAgentConfig, ExecutionStep } from '@/services/multiAgentApi'
import { useAuthStore } from '@/store/authStore'
import styles from './MultiAgentOrchestrator.module.css'

const { Text, Title, Paragraph } = Typography
const { TextArea } = Input
const { Panel } = Collapse

type OrchestrationMode = 'sequential' | 'parallel' | 'routing' | 'loop'

// 执行结果类型
interface ExecutionResult {
  finalOutput: string | Record<string, string> | null
  steps: ExecutionStep[]
  totalDurationMs: number
}

// 快捷模板
const QUICK_TEMPLATES = [
  {
    key: 'analysis',
    name: '内容分析助手',
    icon: <FileTextOutlined />,
    description: '分析文本内容，提取关键信息并生成报告',
    mode: 'sequential' as OrchestrationMode,
    agents: [
      { name: '内容解析', instruction: '你是一个内容解析专家，擅长从文本中提取关键信息、识别主题和情感。请分析输入内容并列出关键要点。' },
      { name: '深度洞察', instruction: '你是一个分析专家，基于提取的关键信息，提供深入的洞察和建议。' },
      { name: '报告生成', instruction: '你是一个专业的报告撰写者，将分析结果整理成结构清晰的分析报告。' },
    ],
    sampleInput: '请输入需要分析的文本内容...',
  },
  {
    key: 'code-review',
    name: '代码审查',
    icon: <CodeOutlined />,
    description: '审查代码质量，发现潜在问题并给出优化建议',
    mode: 'sequential' as OrchestrationMode,
    agents: [
      { name: '代码分析', instruction: '你是一个代码分析专家，负责检查代码的语法、结构和潜在bug。请仔细分析代码并列出发现的问题。' },
      { name: '安全检查', instruction: '你是一个安全专家，检查代码中的安全漏洞和风险，包括SQL注入、XSS、敏感信息泄露等。' },
      { name: '优化建议', instruction: '你是一个代码优化专家，基于前面发现的问题，给出具体的优化建议和改进方案。' },
    ],
    sampleInput: '// 请粘贴需要审查的代码',
  },
  {
    key: 'customer-service',
    name: '智能客服',
    icon: <CustomerServiceOutlined />,
    description: '多角度理解用户问题，提供全面的解答',
    mode: 'routing' as OrchestrationMode,
    agents: [
      { name: '问题分类', instruction: '你是一个问题分类专家，判断用户问题属于哪类：技术问题、订单问题、售后问题还是其他咨询。只回复问题类型。' },
      { name: '技术支持', instruction: '你是一个技术支持专家，负责解答技术相关问题，提供详细的解决方案。' },
      { name: '订单客服', instruction: '你是一个订单客服专家，负责处理订单查询、修改、退款等问题。' },
      { name: '售后服务', instruction: '你是一个售后服务专家，负责处理退换货、投诉、建议等问题。' },
    ],
    sampleInput: '请描述您的问题...',
  },
  {
    key: 'creative-writing',
    name: '创意写作',
    icon: <BulbOutlined />,
    description: '多角度构思创意内容，生成高质量文案',
    mode: 'parallel' as OrchestrationMode,
    agents: [
      { name: '创意策划', instruction: '你是一个创意策划专家，负责构思创意主题和核心概念。' },
      { name: '文案撰写', instruction: '你是一个资深文案，擅长撰写吸引人的营销文案。' },
      { name: '风格润色', instruction: '你是一个文字润色专家，负责优化文案的表达和风格。' },
    ],
    sampleInput: '请输入写作主题或关键词...',
  },
]

const MultiAgentOrchestrator: React.FC = () => {
  // 编排配置状态
  const [mode, setMode] = useState<OrchestrationMode>('sequential')
  const [agents, setAgents] = useState<AgentDefinition[]>([
    { name: '分析专家', instruction: '你是一个数据分析专家，擅长从复杂信息中提取关键洞察。' },
    { name: '写作专家', instruction: '你是一个专业的内容写作专家，擅长将分析结果转化为易读的文章。' },
  ])
  const [input, setInput] = useState('')
  const [loading, setLoading] = useState(false)
  const [result, setResult] = useState<ExecutionResult>({ finalOutput: null, steps: [], totalDurationMs: 0 })
  const [loopConfig, setLoopConfig] = useState({
    maxIterations: 5,
    exitKeyword: '完成',
  })
  const [activeAgentIndex, setActiveAgentIndex] = useState<number | null>(null)
  const [activeTab, setActiveTab] = useState<'result' | 'steps'>('steps')

  // 编排管理状态
  const [currentOrchestration, setCurrentOrchestration] = useState<MultiAgentOrchestration | null>(null)
  const [saveModalVisible, setSaveModalVisible] = useState(false)
  const [publishModalVisible, setPublishModalVisible] = useState(false)
  const [listModalVisible, setListModalVisible] = useState(false)
  const [orchestrations, setOrchestrations] = useState<MultiAgentOrchestration[]>([])
  const [orchestrationName, setOrchestrationName] = useState('')
  const [orchestrationDescription, setOrchestrationDescription] = useState('')
  const [listLoading, setListLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [publishing, setPublishing] = useState(false)

  // 拖拽状态
  const [draggedIndex, setDraggedIndex] = useState<number | null>(null)
  const [agentDrawerVisible, setAgentDrawerVisible] = useState(false)
  const [editingAgentIndex, setEditingAgentIndex] = useState<number | null>(null)

  // 获取当前工作空间 ID
  const { workspaceId } = useAuthStore()
  const effectiveWorkspaceId = workspaceId || '00000000-0000-0000-0000-000000000001'

  // 应用模板
  const applyTemplate = (template: typeof QUICK_TEMPLATES[0]) => {
    setMode(template.mode)
    setAgents(template.agents.map(a => ({ ...a })))
    setInput(template.sampleInput)
    setCurrentOrchestration(null)
    message.success(`已应用模板: ${template.name}`)
  }

  // 模板菜单
  const templateMenuItems: MenuProps['items'] = QUICK_TEMPLATES.map(t => ({
    key: t.key,
    icon: t.icon,
    label: (
      <div>
        <div style={{ fontWeight: 500 }}>{t.name}</div>
        <div style={{ fontSize: 12, color: '#999' }}>{t.description}</div>
      </div>
    ),
    onClick: () => applyTemplate(t),
  }))

  // Agent 拖拽排序
  const handleDragStart = (index: number) => {
    setDraggedIndex(index)
  }

  const handleDragOver = (e: React.DragEvent, index: number) => {
    e.preventDefault()
    if (draggedIndex === null || draggedIndex === index) return
    
    const newAgents = [...agents]
    const [draggedAgent] = newAgents.splice(draggedIndex, 1)
    newAgents.splice(index, 0, draggedAgent)
    setAgents(newAgents)
    setDraggedIndex(index)
  }

  const handleDragEnd = () => {
    setDraggedIndex(null)
  }

  // 打开 Agent 编辑抽屉
  const openAgentDrawer = (index: number) => {
    setEditingAgentIndex(index)
    setAgentDrawerVisible(true)
  }

  // 加载编排列表
  const loadOrchestrations = async () => {
    setListLoading(true)
    try {
      const response = await multiAgentApi.listOrchestrations(effectiveWorkspaceId)
      setOrchestrations(response.content || [])
    } catch (error: any) {
      message.error('加载编排列表失败: ' + error.message)
    } finally {
      setListLoading(false)
    }
  }

  useEffect(() => {
    if (listModalVisible) {
      loadOrchestrations()
    }
  }, [listModalVisible])

  const handleAddAgent = () => {
    const newAgent: AgentDefinition = {
      name: `Agent ${agents.length + 1}`,
      instruction: '你是一个有帮助的AI助手。',
    }
    setAgents([...agents, newAgent])
    message.success('已添加新 Agent')
  }

  const handleRemoveAgent = (index: number) => {
    if (agents.length <= 1) {
      message.warning('至少需要保留一个 Agent')
      return
    }
    const newAgents = agents.filter((_, i) => i !== index)
    setAgents(newAgents)
    message.success('已删除 Agent')
  }

  const handleAgentChange = (index: number, field: keyof AgentDefinition, value: string) => {
    const newAgents = [...agents]
    newAgents[index] = { ...newAgents[index], [field]: value }
    setAgents(newAgents)
  }

  const handleDuplicateAgent = (index: number) => {
    const newAgent = { ...agents[index], name: `${agents[index].name} (副本)` }
    const newAgents = [...agents]
    newAgents.splice(index + 1, 0, newAgent)
    setAgents(newAgents)
    message.success('已复制 Agent')
  }

  const handleExecute = async () => {
    if (!input.trim()) {
      message.warning('请输入内容')
      return
    }
    if (agents.length === 0) {
      message.warning('请至少添加一个 Agent')
      return
    }

    setLoading(true)
    setResult({ finalOutput: null, steps: [], totalDurationMs: 0 })

    try {
      let response: any
      let finalOutput: string | Record<string, string> = ''
      let steps: ExecutionStep[] = []
      let totalDurationMs = 0

      switch (mode) {
        case 'sequential':
          response = await multiAgentApi.sequentialExecute({ agents, input })
          finalOutput = response.output
          steps = response.steps || []
          totalDurationMs = response.totalDurationMs || 0
          break
        case 'parallel':
          response = await multiAgentApi.parallelExecute({ agents, input })
          finalOutput = response.outputs
          steps = response.steps || []
          totalDurationMs = response.totalDurationMs || 0
          break
        case 'routing':
          response = await multiAgentApi.routingExecute({ agents, input })
          finalOutput = response.output
          steps = response.steps || []
          totalDurationMs = response.totalDurationMs || 0
          break
        case 'loop':
          response = await multiAgentApi.loopExecute({
            agent: agents[0],
            input,
            maxIterations: loopConfig.maxIterations,
            exitKeyword: loopConfig.exitKeyword,
          })
          finalOutput = response.output
          steps = response.steps || []
          totalDurationMs = response.totalDurationMs || 0
          break
      }
      
      setResult({ finalOutput, steps, totalDurationMs })
      setActiveTab('steps') // 默认显示执行步骤
      message.success('执行完成')
    } catch (error: any) {
      message.error(error.message || '执行失败')
    } finally {
      setLoading(false)
    }
  }

  // 保存编排
  const handleSave = async () => {
    if (!orchestrationName.trim()) {
      message.warning('请输入编排名称')
      return
    }

    setSaving(true)
    try {
      const orchestrationData: MultiAgentOrchestration = {
        name: orchestrationName,
        description: orchestrationDescription,
        mode,
        agents: agents.map(a => ({
          name: a.name,
          instruction: a.instruction,
          tools: a.tools,
        })),
        loopConfig: mode === 'loop' ? loopConfig : undefined,
        workspaceId: effectiveWorkspaceId,
        status: 'draft',
      }

      let saved: MultiAgentOrchestration
      if (currentOrchestration?.id) {
        saved = await multiAgentApi.updateOrchestration(currentOrchestration.id, orchestrationData)
      } else {
        saved = await multiAgentApi.createOrchestration(orchestrationData)
      }
      
      setCurrentOrchestration(saved)
      message.success('保存成功')
      setSaveModalVisible(false)
    } catch (error: any) {
      message.error('保存失败: ' + error.message)
    } finally {
      setSaving(false)
    }
  }

  // 发布编排
  const handlePublish = async () => {
    if (!currentOrchestration?.id) {
      message.warning('请先保存编排')
      return
    }

    setPublishing(true)
    try {
      const published = await multiAgentApi.publishOrchestration(currentOrchestration.id)
      setCurrentOrchestration(published)
      message.success('发布成功')
    } catch (error: any) {
      message.error('发布失败: ' + error.message)
    } finally {
      setPublishing(false)
    }
  }

  // 取消发布
  const handleUnpublish = async () => {
    if (!currentOrchestration?.id) return

    try {
      const unpublished = await multiAgentApi.unpublishOrchestration(currentOrchestration.id)
      setCurrentOrchestration(unpublished)
      message.success('已取消发布')
    } catch (error: any) {
      message.error('取消发布失败: ' + error.message)
    }
  }

  // 加载编排到编辑器
  const handleLoadOrchestration = async (orchestration: MultiAgentOrchestration) => {
    setCurrentOrchestration(orchestration)
    setMode(orchestration.mode as OrchestrationMode)
    setAgents(orchestration.agents.map(a => ({
      name: a.name,
      instruction: a.instruction,
      tools: a.tools,
    })))
    if (orchestration.loopConfig) {
      setLoopConfig({
        maxIterations: orchestration.loopConfig.maxIterations || 5,
        exitKeyword: orchestration.loopConfig.exitKeyword || '',
      })
    }
    setListModalVisible(false)
    message.success('已加载编排: ' + orchestration.name)
  }

  // 新建编排
  const handleNew = () => {
    setCurrentOrchestration(null)
    setAgents([
      { name: '分析专家', instruction: '你是一个数据分析专家，擅长从复杂信息中提取关键洞察。' },
      { name: '写作专家', instruction: '你是一个专业的内容写作专家，擅长将分析结果转化为易读的文章。' },
    ])
    setMode('sequential')
    message.info('已创建新编排')
  }

  // 复制 API 端点
  const [copied, setCopied] = useState(false)
  const copyApiEndpoint = () => {
    if (currentOrchestration?.publishToken) {
      const endpoint = `/api/v1/multi-agent/public/${currentOrchestration.publishToken}/execute`
      navigator.clipboard.writeText(endpoint)
      setCopied(true)
      setTimeout(() => setCopied(false), 2000)
      message.success('已复制 API 端点')
    }
  }

  const modeConfig = {
    sequential: {
      icon: <SwapOutlined />,
      title: '顺序执行',
      description: 'Agent 按顺序依次执行，前一个的输出作为后一个的输入',
      color: '#1890ff',
    },
    parallel: {
      icon: <ThunderboltOutlined />,
      title: '并行执行',
      description: '所有 Agent 同时执行，结果合并展示',
      color: '#52c41a',
    },
    routing: {
      icon: <SettingOutlined />,
      title: '智能路由',
      description: '根据输入内容自动选择最合适的 Agent 执行',
      color: '#722ed1',
    },
    loop: {
      icon: <SyncOutlined />,
      title: '循环执行',
      description: 'Agent 循环执行直到满足退出条件',
      color: '#fa8c16',
    },
  }

  const orchestrationColumns = [
    {
      title: '名称',
      dataIndex: 'name',
      key: 'name',
    },
    {
      title: '模式',
      dataIndex: 'mode',
      key: 'mode',
      render: (mode: string) => (
        <Tag color={modeConfig[mode as OrchestrationMode]?.color}>{modeConfig[mode as OrchestrationMode]?.title}</Tag>
      ),
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      render: (status: string) => (
        <Tag color={status === 'published' ? 'green' : 'default'}>
          {status === 'published' ? '已发布' : '草稿'}
        </Tag>
      ),
    },
    {
      title: '创建时间',
      dataIndex: 'createdAt',
      key: 'createdAt',
      render: (date: string) => date ? new Date(date).toLocaleString() : '-',
    },
    {
      title: '操作',
      key: 'action',
      render: (_: any, record: MultiAgentOrchestration) => (
        <Space>
          <Button type="link" size="small" onClick={() => handleLoadOrchestration(record)}>
            编辑
          </Button>
          <Popconfirm
            title="确定删除此编排？"
            onConfirm={async () => {
              try {
                await multiAgentApi.deleteOrchestration(record.id!)
                message.success('删除成功')
                loadOrchestrations()
              } catch (error: any) {
                message.error('删除失败: ' + error.message)
              }
            }}
          >
            <Button type="link" size="small" danger>
              删除
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ]

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div className={styles.titleSection}>
          <RobotOutlined className={styles.titleIcon} />
          <div>
            <Title level={3} style={{ margin: 0 }}>
              多智能体编排
              {currentOrchestration && (
                <Tag color={currentOrchestration.status === 'published' ? 'green' : 'blue'} style={{ marginLeft: 8 }}>
                  {currentOrchestration.name}
                </Tag>
              )}
            </Title>
            <Text type="secondary">配置和编排多个 AI Agent 协同工作</Text>
          </div>
        </div>
        <Space>
          <Dropdown menu={{ items: templateMenuItems }} placement="bottomLeft">
            <Button icon={<AppstoreAddOutlined />}>
              快捷模板
            </Button>
          </Dropdown>
          <Button icon={<HistoryOutlined />} onClick={() => setListModalVisible(true)}>
            我的编排
          </Button>
          <Button icon={<PlusOutlined />} onClick={handleNew}>
            新建
          </Button>
          <Button
            type="default"
            icon={<SaveOutlined />}
            onClick={() => {
              setOrchestrationName(currentOrchestration?.name || '')
              setOrchestrationDescription(currentOrchestration?.description || '')
              setSaveModalVisible(true)
            }}
          >
            保存
          </Button>
          {currentOrchestration?.status === 'published' ? (
            <Button icon={<CloudDownloadOutlined />} onClick={handleUnpublish}>
              取消发布
            </Button>
          ) : (
            <Button
              type="primary"
              icon={<CloudUploadOutlined />}
              onClick={() => setPublishModalVisible(true)}
              disabled={!currentOrchestration?.id}
            >
              发布
            </Button>
          )}
          <Button
            type="primary"
            icon={<PlayCircleOutlined />}
            onClick={handleExecute}
            loading={loading}
            size="large"
          >
            执行编排
          </Button>
        </Space>
      </div>

      {/* 发布信息 */}
      {currentOrchestration?.status === 'published' && currentOrchestration.publishToken && (
        <Alert
          type="success"
          showIcon
          icon={<ApiOutlined />}
          message="编排已发布"
          description={
            <Space>
              <Text>公开 API 端点：</Text>
              <Text code>/api/v1/multi-agent/public/{currentOrchestration.publishToken}/execute</Text>
              <Button
                type="link"
                size="small"
                icon={copied ? <CheckOutlined /> : <CopyOutlined />}
                onClick={copyApiEndpoint}
              >
                {copied ? '已复制' : '复制'}
              </Button>
            </Space>
          }
          style={{ marginBottom: 16 }}
        />
      )}

      <Row gutter={24}>
        <Col span={14}>
          <Card className={styles.configCard} title="编排配置">
            <div className={styles.modeSelector}>
              <Text strong>编排模式</Text>
              <div className={styles.modeButtons}>
                {(Object.keys(modeConfig) as OrchestrationMode[]).map((key) => (
                  <Tooltip key={key} title={modeConfig[key].description}>
                    <Button
                      type={mode === key ? 'primary' : 'default'}
                      icon={modeConfig[key].icon}
                      onClick={() => setMode(key)}
                      style={mode === key ? { backgroundColor: modeConfig[key].color, borderColor: modeConfig[key].color } : {}}
                    >
                      {modeConfig[key].title}
                    </Button>
                  </Tooltip>
                ))}
              </div>
            </div>

            {mode === 'loop' && (
              <Alert
                message="循环执行仅使用第一个 Agent"
                description="循环执行模式下，只会使用 Agent 列表中的第一个 Agent 进行循环执行。"
                type="info"
                showIcon
                style={{ marginBottom: 16 }}
              />
            )}

            {mode === 'loop' && (
              <Card size="small" title="循环配置" style={{ marginBottom: 16 }}>
                <Row gutter={16}>
                  <Col span={12}>
                    <Form.Item label="最大迭代次数">
                      <InputNumber
                        min={1}
                        max={20}
                        value={loopConfig.maxIterations}
                        onChange={(v) => setLoopConfig({ ...loopConfig, maxIterations: v || 5 })}
                        style={{ width: '100%' }}
                      />
                    </Form.Item>
                  </Col>
                  <Col span={12}>
                    <Form.Item label="退出关键词">
                      <Input
                        value={loopConfig.exitKeyword}
                        onChange={(e) => setLoopConfig({ ...loopConfig, exitKeyword: e.target.value })}
                        placeholder="输出包含此词时退出"
                      />
                    </Form.Item>
                  </Col>
                </Row>
              </Card>
            )}

            <Divider>Agent 配置 ({agents.length})</Divider>

            {/* 可视化流程图 */}
            <div className={styles.flowDiagram}>
              <div className={styles.flowNode}>
                <Avatar style={{ backgroundColor: '#1890ff' }}>输入</Avatar>
                <Text type="secondary">用户输入</Text>
              </div>
              <ArrowRightOutlined className={styles.flowArrow} />
              {agents.map((agent, index) => (
                <React.Fragment key={index}>
                  <div 
                    className={`${styles.flowNode} ${draggedIndex === index ? styles.dragging : ''}`}
                    draggable
                    onDragStart={() => handleDragStart(index)}
                    onDragOver={(e) => handleDragOver(e, index)}
                    onDragEnd={handleDragEnd}
                  >
                    <Avatar style={{ backgroundColor: modeConfig[mode].color }}>
                      {index + 1}
                    </Avatar>
                    <Text ellipsis style={{ maxWidth: 80 }}>{agent.name}</Text>
                  </div>
                  {index < agents.length - 1 && (
                    mode === 'parallel' ? (
                      <div className={styles.parallelConnector}>
                        <div className={styles.parallelLine} />
                      </div>
                    ) : (
                      <ArrowRightOutlined className={styles.flowArrow} />
                    )
                  )}
                </React.Fragment>
              ))}
              <ArrowRightOutlined className={styles.flowArrow} />
              <div className={styles.flowNode}>
                <Avatar style={{ backgroundColor: '#52c41a' }}>输出</Avatar>
                <Text type="secondary">最终结果</Text>
              </div>
            </div>

            {/* Agent 卡片列表 */}
            <div className={styles.agentCards}>
              {agents.map((agent, index) => (
                <div
                  key={index}
                  className={`${styles.agentCard} ${draggedIndex === index ? styles.dragging : ''}`}
                  draggable
                  onDragStart={() => handleDragStart(index)}
                  onDragOver={(e) => handleDragOver(e, index)}
                  onDragEnd={handleDragEnd}
                >
                  <div className={styles.agentCardHeader}>
                    <Space>
                      <HolderOutlined className={styles.dragHandle} />
                      <Avatar style={{ backgroundColor: modeConfig[mode].color }}>
                        {index + 1}
                      </Avatar>
                      <Text strong>{agent.name}</Text>
                      {mode === 'sequential' && index > 0 && (
                        <Tag color="blue" style={{ marginLeft: 4 }}>
                          ← {agents[index - 1].name}
                        </Tag>
                      )}
                    </Space>
                    <Space>
                      <Tooltip title="编辑">
                        <Button
                          type="text"
                          size="small"
                          icon={<EditOutlined />}
                          onClick={() => openAgentDrawer(index)}
                        />
                      </Tooltip>
                      <Tooltip title="复制">
                        <Button
                          type="text"
                          size="small"
                          icon={<CopyOutlined />}
                          onClick={() => handleDuplicateAgent(index)}
                        />
                      </Tooltip>
                      <Tooltip title="删除">
                        <Button
                          type="text"
                          size="small"
                          danger
                          icon={<DeleteOutlined />}
                          onClick={() => handleRemoveAgent(index)}
                          disabled={agents.length <= 1}
                        />
                      </Tooltip>
                    </Space>
                  </div>
                  <Paragraph 
                    type="secondary" 
                    ellipsis={{ rows: 2 }}
                    style={{ marginBottom: 0, fontSize: 12 }}
                  >
                    {agent.instruction}
                  </Paragraph>
                </div>
              ))}
            </div>

            <Button
              type="dashed"
              icon={<PlusOutlined />}
              onClick={handleAddAgent}
              block
              style={{ marginTop: 16 }}
            >
              添加 Agent
            </Button>
          </Card>

          <Card className={styles.inputCard} title="输入内容" style={{ marginTop: 16 }}>
            <TextArea
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="输入要处理的内容..."
              rows={6}
              className={styles.inputTextarea}
            />
          </Card>
        </Col>

        <Col span={10}>
          <Card className={styles.resultCard} title={
            <Space>
              <span>执行结果</span>
              {result.totalDurationMs > 0 && (
                <Tag color="blue">总耗时: {(result.totalDurationMs / 1000).toFixed(2)}s</Tag>
              )}
            </Space>
          }>
            {loading ? (
              <div className={styles.loadingContainer}>
                <Spin size="large" />
                <Text type="secondary" style={{ marginTop: 16 }}>
                  正在执行编排...
                </Text>
              </div>
            ) : result.steps.length > 0 ? (
              <Tabs activeKey={activeTab} onChange={(key) => setActiveTab(key as 'result' | 'steps')}>
                <Tabs.TabPane tab="执行过程" key="steps">
                  <Timeline
                    items={result.steps.map((step, index) => ({
                      color: step.status === 'success' ? 'green' : step.status === 'error' ? 'red' : 'blue',
                      dot: step.status === 'success' ? (
                        <CheckCircleOutlined style={{ fontSize: '16px' }} />
                      ) : step.status === 'error' ? (
                        <ExclamationCircleOutlined style={{ fontSize: '16px' }} />
                      ) : (
                        <ClockCircleOutlined style={{ fontSize: '16px' }} />
                      ),
                      children: (
                        <div key={index} style={{ marginBottom: 16 }}>
                          <div style={{ marginBottom: 8 }}>
                            <Space>
                              <Tag color={step.status === 'success' ? 'success' : 'error'}>
                                {step.agentName}
                              </Tag>
                              <Text type="secondary">{step.durationMs}ms</Text>
                            </Space>
                          </div>
                          <Card size="small" style={{ backgroundColor: '#fafafa' }}>
                            {step.output && (
                              <Paragraph 
                                style={{ whiteSpace: 'pre-wrap', marginBottom: 0, maxHeight: 200, overflow: 'auto' }}
                                ellipsis={{ rows: 6, expandable: true, symbol: '展开' }}
                              >
                                {step.output}
                              </Paragraph>
                            )}
                            {step.errorMessage && (
                              <Text type="danger">{step.errorMessage}</Text>
                            )}
                          </Card>
                        </div>
                      ),
                    }))}
                  />
                </Tabs.TabPane>
                <Tabs.TabPane tab="最终结果" key="result">
                  <div className={styles.resultContent}>
                    {typeof result.finalOutput === 'string' ? (
                      <div className={styles.singleResult}>
                        <Paragraph style={{ whiteSpace: 'pre-wrap' }}>{result.finalOutput}</Paragraph>
                      </div>
                    ) : (
                      <div className={styles.parallelResults}>
                        {result.finalOutput && Object.entries(result.finalOutput).map(([agentName, output]) => (
                          <Card key={agentName} size="small" className={styles.agentResultCard}>
                            <div className={styles.agentResultHeader}>
                              <Text strong>{agentName}</Text>
                            </div>
                            <Paragraph style={{ whiteSpace: 'pre-wrap', marginBottom: 0 }}>
                              {output}
                            </Paragraph>
                          </Card>
                        ))}
                      </div>
                    )}
                  </div>
                </Tabs.TabPane>
              </Tabs>
            ) : (
              <Empty description="配置编排并点击执行按钮" />
            )}
          </Card>

          <Card className={styles.helpCard} title="编排模式说明" style={{ marginTop: 16 }}>
            <Collapse ghost>
              {Object.entries(modeConfig).map(([key, config]) => (
                <Panel
                  key={key}
                  header={
                    <Space>
                      <span style={{ color: config.color }}>{config.icon}</span>
                      <Text strong>{config.title}</Text>
                    </Space>
                  }
                >
                  <Text type="secondary">{config.description}</Text>
                </Panel>
              ))}
            </Collapse>
          </Card>
        </Col>
      </Row>

      {/* 保存弹窗 */}
      <Modal
        title="保存编排"
        open={saveModalVisible}
        onOk={handleSave}
        onCancel={() => setSaveModalVisible(false)}
        confirmLoading={saving}
      >
        <Form layout="vertical">
          <Form.Item label="编排名称" required>
            <Input
              value={orchestrationName}
              onChange={(e) => setOrchestrationName(e.target.value)}
              placeholder="输入编排名称"
            />
          </Form.Item>
          <Form.Item label="描述">
            <TextArea
              value={orchestrationDescription}
              onChange={(e) => setOrchestrationDescription(e.target.value)}
              placeholder="输入编排描述（可选）"
              rows={3}
            />
          </Form.Item>
        </Form>
      </Modal>

      {/* 发布确认弹窗 */}
      <Modal
        title="发布编排"
        open={publishModalVisible}
        onOk={handlePublish}
        onCancel={() => setPublishModalVisible(false)}
        confirmLoading={publishing}
        okText="确认发布"
      >
        <Alert
          message="发布后将生成公开 API 端点"
          description="发布后，其他用户可以通过 API 端点调用此编排。您可以随时取消发布。"
          type="info"
          showIcon
        />
      </Modal>

      {/* 编排列表弹窗 */}
      <Modal
        title="我的编排"
        open={listModalVisible}
        onCancel={() => setListModalVisible(false)}
        footer={null}
        width={800}
      >
        <Table
          columns={orchestrationColumns}
          dataSource={orchestrations}
          rowKey="id"
          loading={listLoading}
          pagination={{ pageSize: 10 }}
        />
      </Modal>

      {/* Agent 编辑抽屉 */}
      <Drawer
        title={editingAgentIndex !== null ? `编辑 Agent: ${agents[editingAgentIndex]?.name}` : '编辑 Agent'}
        placement="right"
        width={480}
        open={agentDrawerVisible}
        onClose={() => {
          setAgentDrawerVisible(false)
          setEditingAgentIndex(null)
        }}
        footer={
          <Space style={{ width: '100%', justifyContent: 'flex-end' }}>
            <Button onClick={() => setAgentDrawerVisible(false)}>取消</Button>
            <Button type="primary" onClick={() => setAgentDrawerVisible(false)}>
              确定
            </Button>
          </Space>
        }
      >
        {editingAgentIndex !== null && agents[editingAgentIndex] && (
          <Form layout="vertical">
            <Form.Item label="Agent 名称" required>
              <Input
                value={agents[editingAgentIndex].name}
                onChange={(e) => handleAgentChange(editingAgentIndex, 'name', e.target.value)}
                placeholder="输入 Agent 名称，如：分析专家"
              />
            </Form.Item>
            <Form.Item label="系统提示词" required>
              <TextArea
                value={agents[editingAgentIndex].instruction}
                onChange={(e) => handleAgentChange(editingAgentIndex, 'instruction', e.target.value)}
                placeholder="定义 Agent 的角色和行为，如：你是一个数据分析专家，擅长从复杂信息中提取关键洞察。"
                rows={6}
                showCount
                maxLength={2000}
              />
            </Form.Item>
            <Divider>高级设置</Divider>
            <Alert
              message="提示"
              description="可以为不同的 Agent 选择不同的模型，以满足不同场景的需求。例如，分析任务可以选择推理能力更强的模型。"
              type="info"
              showIcon
              style={{ marginBottom: 16 }}
            />
            <Form.Item label="模型选择">
              <Select
                defaultValue="qwen-max"
                placeholder="选择模型"
                options={[
                  { label: '通义千问 Max', value: 'qwen-max' },
                  { label: '通义千问 Plus', value: 'qwen-plus' },
                  { label: '通义千问 Turbo', value: 'qwen-turbo' },
                  { label: 'GPT-4', value: 'gpt-4' },
                  { label: 'GPT-3.5 Turbo', value: 'gpt-3.5-turbo' },
                ]}
              />
            </Form.Item>
            <Row gutter={16}>
              <Col span={12}>
                <Form.Item label="Temperature">
                  <InputNumber
                    min={0}
                    max={2}
                    step={0.1}
                    defaultValue={0.7}
                    style={{ width: '100%' }}
                  />
                </Form.Item>
              </Col>
              <Col span={12}>
                <Form.Item label="Max Tokens">
                  <InputNumber
                    min={100}
                    max={8000}
                    step={100}
                    defaultValue={2048}
                    style={{ width: '100%' }}
                  />
                </Form.Item>
              </Col>
            </Row>
          </Form>
        )}
      </Drawer>
    </div>
  )
}

export default MultiAgentOrchestrator