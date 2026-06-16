import React, { useState, useCallback, useEffect } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import ReactFlow, {
  Node,
  Edge,
  addEdge,
  Connection,
  useNodesState,
  useEdgesState,
  Controls,
  Background,
  MiniMap,
  useReactFlow,
  ReactFlowProvider,
} from 'react-flow-renderer'
import { BackgroundVariant } from 'react-flow-renderer'
import {
  Card,
  Button,
  Space,
  message,
  Drawer,
  Form,
  Input,
  Select,
  Tabs,
  Typography,
  Badge,
  Tooltip,
  Modal,
  Spin,
} from 'antd'
import {
  SaveOutlined,
  PlayCircleOutlined,
  ArrowLeftOutlined,
  DeleteOutlined,
  CopyOutlined,
  SettingOutlined,
  CloseOutlined,
  MessageOutlined,
  DatabaseOutlined,
  ToolOutlined,
  ForkOutlined,
  RobotOutlined,
  PlayCircleFilled,
  StopOutlined,
} from '@ant-design/icons'
import type { Workflow, WorkflowNode, WorkflowEdge } from '@/types'
import { workflowApi } from '@/services/workflowApi'
import 'react-flow-renderer/dist/style.css'
import 'react-flow-renderer/dist/theme-default.css'
import styles from './WorkflowDesigner.module.css'

const { Title, Text, Paragraph } = Typography
const { TextArea } = Input
const { Option } = Select

// 节点类型定义
const nodeTypes = [
  {
    type: 'start',
    label: '开始',
    icon: <PlayCircleFilled />,
    color: '#10b981',
    description: '工作流的起始节点',
  },
  {
    type: 'llm',
    label: '大模型',
    icon: <MessageOutlined />,
    color: '#3b82f6',
    description: '调用AI大模型进行推理',
  },
  {
    type: 'knowledge',
    label: '知识库',
    icon: <DatabaseOutlined />,
    color: '#f59e0b',
    description: '从知识库检索相关信息',
  },
  {
    type: 'tool',
    label: '工具',
    icon: <ToolOutlined />,
    color: '#8b5cf6',
    description: '调用外部工具或插件',
  },
  {
    type: 'condition',
    label: '条件分支',
    icon: <ForkOutlined />,
    color: '#ec4899',
    description: '根据条件进行分支判断',
  },
  {
    type: 'agent',
    label: '智能体',
    icon: <RobotOutlined />,
    color: '#06b6d4',
    description: '自主决策的智能体节点',
  },
  {
    type: 'end',
    label: '结束',
    icon: <StopOutlined />,
    color: '#ef4444',
    description: '工作流的结束节点',
  },
]

// 自定义节点组件
const CustomNode = ({ data, selected }: any) => {
  const nodeType = nodeTypes.find((t) => t.type === data.type) || nodeTypes[0]

  return (
    <div
      className={`${styles.customNode} ${selected ? styles.selected : ''}`}
      style={{ borderColor: nodeType.color }}
    >
      <div className={styles.nodeIcon} style={{ backgroundColor: `${nodeType.color}20`, color: nodeType.color }}>
        {nodeType.icon}
      </div>
      <div className={styles.nodeContent}>
        <Text className={styles.nodeLabel}>{data.name || nodeType.label}</Text>
        <Text className={styles.nodeDesc} type="secondary">
          {data.description || nodeType.description}
        </Text>
      </div>
      {data.status && (
        <Badge
          status={data.status === 'running' ? 'processing' : data.status === 'completed' ? 'success' : 'error'}
          className={styles.nodeStatus}
        />
      )}
    </div>
  )
}

const nodeTypesMap = {
  custom: CustomNode,
}

interface FlowContentProps {
  workflowId?: string
}

const FlowContent: React.FC<FlowContentProps> = ({ workflowId }) => {
  const navigate = useNavigate()
  const { project } = useReactFlow()
  const [nodes, setNodes, onNodesChange] = useNodesState([])
  const [edges, setEdges, onEdgesChange] = useEdgesState([])
  const [workflow, setWorkflow] = useState<Workflow | null>(null)
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [selectedNode, setSelectedNode] = useState<Node | null>(null)
  const [isConfigOpen, setIsConfigOpen] = useState(false)
  const [isDebugOpen, setIsDebugOpen] = useState(false)
  const [debugResult, setDebugResult] = useState<any>(null)
  const [nodeForm] = Form.useForm()

  // 加载工作流数据
  useEffect(() => {
    if (workflowId) {
      loadWorkflow(workflowId)
    } else {
      // 新建工作流，添加默认开始和结束节点
      setNodes([
        {
          id: 'start',
          type: 'custom',
          position: { x: 100, y: 200 },
          data: { type: 'start', name: '开始', description: '工作流开始' },
        },
        {
          id: 'end',
          type: 'custom',
          position: { x: 500, y: 200 },
          data: { type: 'end', name: '结束', description: '工作流结束' },
        },
      ])
    }
  }, [workflowId])

  const loadWorkflow = async (id: string) => {
    setLoading(true)
    try {
      const response = await workflowApi.getWorkflow(id)
      console.log('工作流数据:', response)
      setWorkflow(response)
      
      // 检查是否有 definition 字段，解析 JSON 字符串
      let definition: any = response.definition || response
      if (typeof definition === 'string') {
        try {
          definition = JSON.parse(definition)
        } catch (e) {
          definition = { nodes: [], edges: [] }
        }
      }
      const nodes = definition.nodes || []
      const edges = definition.edges || []
      
      console.log('节点数据:', nodes)
      console.log('边数据:', edges)
      
      // 转换后端数据为ReactFlow格式
      const flowNodes = nodes.map((n: any) => {
        // position 可能是数组或对象格式
        const pos = Array.isArray(n.position) 
          ? { x: n.position[0] || 0, y: n.position[1] || 0 }
          : (n.position || { x: 0, y: 0 })
        return {
          id: n.id,
          type: 'custom',
          position: pos,
          data: { ...n.data, type: n.type, description: n.data?.description || '' },
        }
      })
      const flowEdges = edges.map((e: WorkflowEdge) => ({
        id: e.id,
        source: e.source,
        target: e.target,
        sourceHandle: e.sourceHandle,
        targetHandle: e.targetHandle,
        animated: true,
      }))
      console.log('转换后的节点:', flowNodes)
      console.log('转换后的边:', flowEdges)
      setNodes(flowNodes)
      setEdges(flowEdges)
    } catch (error) {
      console.error('加载工作流失败:', error)
      message.error('加载工作流失败')
    } finally {
      setLoading(false)
    }
  }

  const onConnect = useCallback(
    (params: Connection) => setEdges((eds) => addEdge({ ...params, animated: true }, eds)),
    [setEdges]
  )

  const onNodeClick = (_: React.MouseEvent, node: Node) => {
    setSelectedNode(node)
    nodeForm.setFieldsValue({
      name: node.data.name,
      description: node.data.description,
      ...node.data.config,
    })
    setIsConfigOpen(true)
  }

  const handleAddNode = (type: string) => {
    const nodeType = nodeTypes.find((t) => t.type === type)
    if (!nodeType) return

    const newNode: Node = {
      id: `${type}_${Date.now()}`,
      type: 'custom',
      position: project({ x: 400, y: 200 }),
      data: {
        type,
        name: nodeType.label,
        description: nodeType.description,
        config: {},
      },
    }
    setNodes((nds) => [...nds, newNode])
    message.success(`已添加${nodeType.label}节点`)
  }

  const handleDeleteNode = () => {
    if (!selectedNode) return
    setNodes((nds) => nds.filter((n) => n.id !== selectedNode.id))
    setEdges((eds) => eds.filter((e) => e.source !== selectedNode.id && e.target !== selectedNode.id))
    setIsConfigOpen(false)
    setSelectedNode(null)
    message.success('节点已删除')
  }

  const handleSaveNodeConfig = (values: any) => {
    if (!selectedNode) return
    setNodes((nds) =>
      nds.map((n) =>
        n.id === selectedNode.id
          ? { ...n, data: { ...n.data, name: values.name, description: values.description, config: values } }
          : n
      )
    )
    setIsConfigOpen(false)
    message.success('节点配置已保存')
  }

  const handleSaveWorkflow = async () => {
    setSaving(true)
    try {
      const workflowData: any = {
        name: workflow?.name || '未命名工作流',
        description: workflow?.description,
        definition: {
          nodes: nodes.map((n) => ({
            id: n.id,
            type: n.data.type,
            position: [n.position.x, n.position.y],
            data: n.data,
          })),
          edges: edges.map((e) => ({
            id: e.id,
            source: e.source,
            target: e.target,
            sourceHandle: e.sourceHandle || undefined,
            targetHandle: e.targetHandle || undefined,
          })),
        },
      }

      if (workflowId) {
        await workflowApi.updateWorkflow(workflowId, workflowData)
      } else {
        await workflowApi.createWorkflow(workflowData)
      }
      message.success('工作流已保存')
    } catch (error) {
      message.error('保存失败')
    } finally {
      setSaving(false)
    }
  }

  const handleDebugRun = async () => {
    if (!workflowId) {
      message.warning('请先保存工作流')
      return
    }
    setIsDebugOpen(true)
    setDebugResult(null)
    try {
      const result = await workflowApi.executeWorkflow(workflowId, { input: '测试输入' })
      setDebugResult(result)
    } catch (error) {
      message.error('运行失败')
    }
  }

  return (
    <div className={styles.designer}>
      {/* 顶部工具栏 */}
      <div className={styles.toolbar}>
        <div className={styles.toolbarLeft}>
          <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/workflows')}>
            返回
          </Button>
          <div className={styles.workflowInfo}>
            <Title level={5} className={styles.workflowName}>
              {workflow?.name || '未命名工作流'}
            </Title>
            <Badge status={workflow?.status === 'published' ? 'success' : 'default'} text={workflow?.status === 'published' ? '已发布' : '草稿'} />
          </div>
        </div>
        <Space>
          <Button icon={<SaveOutlined />} loading={saving} onClick={handleSaveWorkflow}>
            保存
          </Button>
          <Button type="primary" icon={<PlayCircleOutlined />} onClick={handleDebugRun}>
            调试运行
          </Button>
        </Space>
      </div>

      {/* 左侧节点面板 */}
      <div className={styles.nodePanel}>
        <Title level={5} className={styles.panelTitle}>
          组件
        </Title>
        <div className={styles.nodeList}>
          {nodeTypes.map((nodeType) => (
            <Tooltip key={nodeType.type} title={nodeType.description} placement="right">
              <div className={styles.nodeItem} onClick={() => handleAddNode(nodeType.type)}>
                <div className={styles.nodeItemIcon} style={{ backgroundColor: `${nodeType.color}20`, color: nodeType.color }}>
                  {nodeType.icon}
                </div>
                <div className={styles.nodeItemInfo}>
                  <Text className={styles.nodeItemLabel}>{nodeType.label}</Text>
                  <Text className={styles.nodeItemDesc} type="secondary">
                    {nodeType.description}
                  </Text>
                </div>
              </div>
            </Tooltip>
          ))}
        </div>
      </div>

      {/* 画布区域 */}
      <div className={styles.canvas}>
        <Spin spinning={loading}>
          <ReactFlow
            nodes={nodes}
            edges={edges}
            onNodesChange={onNodesChange}
            onEdgesChange={onEdgesChange}
            onConnect={onConnect}
            onNodeClick={onNodeClick}
            nodeTypes={nodeTypesMap}
            fitView
            deleteKeyCode={['Backspace', 'Delete']}
          >
            <Controls />
            <MiniMap
              nodeStrokeWidth={3}
            />
            <Background variant={BackgroundVariant.Dots} gap={12} size={1} />
          </ReactFlow>
        </Spin>
      </div>

      {/* 节点配置抽屉 */}
      <Drawer
        title={
          <div className={styles.drawerTitle}>
            <SettingOutlined />
            <span>节点配置</span>
          </div>
        }
        placement="right"
        onClose={() => setIsConfigOpen(false)}
        open={isConfigOpen}
        width={400}
        extra={
          selectedNode && selectedNode.data.type !== 'start' && selectedNode.data.type !== 'end' ? (
            <Button danger icon={<DeleteOutlined />} size="small" onClick={handleDeleteNode}>
              删除
            </Button>
          ) : null
        }
      >
        {selectedNode && (
          <Form form={nodeForm} layout="vertical" onFinish={handleSaveNodeConfig}>
            <Form.Item name="name" label="节点名称" rules={[{ required: true }]}>
              <Input placeholder="输入节点名称" />
            </Form.Item>
            <Form.Item name="description" label="节点描述">
              <TextArea rows={2} placeholder="描述这个节点的功能" />
            </Form.Item>

            {selectedNode.data.type === 'llm' && (
              <>
                <Form.Item name="model" label="选择模型">
                  <Select placeholder="选择AI模型">
                    <Option value="qwen-turbo">通义千问 Turbo</Option>
                    <Option value="qwen-plus">通义千问 Plus</Option>
                    <Option value="qwen-max">通义千问 Max</Option>
                    <Option value="gpt-3.5-turbo">GPT-3.5 Turbo</Option>
                    <Option value="gpt-4">GPT-4</Option>
                  </Select>
                </Form.Item>
                <Form.Item name="prompt" label="提示词模板">
                  <TextArea rows={4} placeholder="输入提示词模板，使用 {{变量名}} 引用输入" />
                </Form.Item>
                <Form.Item name="temperature" label="温度">
                  <Select defaultValue={0.7}>
                    <Option value={0}>精确 (0)</Option>
                    <Option value={0.7}>平衡 (0.7)</Option>
                    <Option value={1.0}>创意 (1.0)</Option>
                  </Select>
                </Form.Item>
              </>
            )}

            {selectedNode.data.type === 'knowledge' && (
              <>
                <Form.Item name="knowledgeBaseId" label="选择知识库">
                  <Select placeholder="选择要检索的知识库">
                    <Option value="kb1">产品文档知识库</Option>
                    <Option value="kb2">FAQ知识库</Option>
                  </Select>
                </Form.Item>
                <Form.Item name="topK" label="检索数量">
                  <Select defaultValue={5}>
                    <Option value={3}>Top 3</Option>
                    <Option value={5}>Top 5</Option>
                    <Option value={10}>Top 10</Option>
                  </Select>
                </Form.Item>
              </>
            )}

            {selectedNode.data.type === 'tool' && (
              <>
                <Form.Item name="toolId" label="选择工具">
                  <Select placeholder="选择要调用的工具">
                    <Option value="search">网络搜索</Option>
                    <Option value="calculator">计算器</Option>
                    <Option value="weather">天气查询</Option>
                    <Option value="translate">翻译</Option>
                  </Select>
                </Form.Item>
              </>
            )}

            {selectedNode.data.type === 'condition' && (
              <>
                <Form.Item name="condition" label="条件表达式">
                  <TextArea rows={2} placeholder="例如: {{input}} > 0" />
                </Form.Item>
              </>
            )}

            {selectedNode.data.type === 'agent' && (
              <>
                <Form.Item name="tools" label="可用工具">
                  <Select mode="multiple" placeholder="选择智能体可调用的工具">
                    <Option value="search">网络搜索</Option>
                    <Option value="calculator">计算器</Option>
                    <Option value="weather">天气查询</Option>
                  </Select>
                </Form.Item>
                <Form.Item name="maxIterations" label="最大迭代次数">
                  <Select defaultValue={5}>
                    <Option value={3}>3次</Option>
                    <Option value={5}>5次</Option>
                    <Option value={10}>10次</Option>
                  </Select>
                </Form.Item>
              </>
            )}

            <Form.Item className={styles.drawerFooter}>
              <Button onClick={() => setIsConfigOpen(false)} style={{ marginRight: 8 }}>
                取消
              </Button>
              <Button type="primary" htmlType="submit">
                保存
              </Button>
            </Form.Item>
          </Form>
        )}
      </Drawer>

      {/* 调试结果弹窗 */}
      <Modal
        title="调试运行"
        open={isDebugOpen}
        onCancel={() => setIsDebugOpen(false)}
        footer={[
          <Button key="close" onClick={() => setIsDebugOpen(false)}>
            关闭
          </Button>,
        ]}
        width={600}
      >
        {debugResult ? (
          <div className={styles.debugResult}>
            <div className={styles.debugSection}>
              <Text strong>执行ID:</Text>
              <Text code>{debugResult.executionId}</Text>
            </div>
            <div className={styles.debugSection}>
              <Text strong>状态:</Text>
              <Badge status="success" text="执行成功" />
            </div>
            <div className={styles.debugSection}>
              <Text strong>输出结果:</Text>
              <pre className={styles.debugOutput}>{JSON.stringify(debugResult, null, 2)}</pre>
            </div>
          </div>
        ) : (
          <div className={styles.debugLoading}>
            <Spin />
            <Text>正在执行工作流...</Text>
          </div>
        )}
      </Modal>
    </div>
  )
}

const WorkflowDesigner: React.FC = () => {
  const { id } = useParams<{ id: string }>()

  return (
    <div className={styles.container}>
      <ReactFlowProvider>
        <FlowContent workflowId={id} />
      </ReactFlowProvider>
    </div>
  )
}

export default WorkflowDesigner
