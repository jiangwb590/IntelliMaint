import React, { useState, useCallback, useEffect, useRef, useMemo } from 'react'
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
  ReactFlowProvider,
  useReactFlow,
  MarkerType,
  Handle,
  Position,
} from 'react-flow-renderer'
import {
  Button,
  Space,
  message,
  Drawer,
  Form,
  Input,
  Select,
  Tabs,
  Typography,
  Card,
  Collapse,
  Divider,
  InputNumber,
  Slider,
  Tag,
  Tooltip,
  Spin,
  Checkbox,
  Radio,
 Modal,
 Alert,
} from 'antd'
import {
  SaveOutlined,
  PlayCircleOutlined,
  ArrowLeftOutlined,
  PlusOutlined,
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
  HomeOutlined,
  FlagOutlined,
  ThunderboltOutlined,
  WarningOutlined,
  SyncOutlined,
  ApiOutlined,
  GlobalOutlined,
  DownOutlined,
  UserOutlined,
} from '@ant-design/icons'
import type { Workflow } from '@/types'
import { workflowApi, type ExecutionLog } from '@/services/workflowApi'
import { pluginApi } from '@/services/pluginApi'
import { promptApi } from '@/services/promptApi'
import { useAuthStore } from '@/store/authStore'
import 'react-flow-renderer/dist/style.css'
import 'react-flow-renderer/dist/theme-default.css'
import styles from './WorkflowDesignerNew.module.css'

const { Title, Text, Paragraph } = Typography

// 工具参数输入组件
const ToolParamInput: React.FC<{
  nodes: Node[]
  param: any
  value?: any
  onChange?: (value: any) => void
}> = ({ nodes, param, value, onChange }) => {
  const [inputType, setInputType] = useState<'value' | 'variable'>('value')
  const [inputValue, setInputValue] = useState('')
  const [selectedVariable, setSelectedVariable] = useState('')

  // 获取可用的变量列表
  const availableVariables = useMemo(() => {
    const vars: { label: string; value: string }[] = []
    nodes.forEach(node => {
      // 获取节点的输出字段
      const outputs = node.data?.outputs || []
      outputs.forEach((output: any) => {
        vars.push({
          label: `${node.data?.name || node.id}.${output.name}`,
          value: `{{${node.id}.${output.name}}}`,
        })
      })
      // 特殊处理：开始节点的query输入
      if (node.data?.type === 'start') {
        const inputs = node.data?.inputs || []
        inputs.forEach((input: any) => {
          vars.push({
            label: `${node.data?.name || node.id}.${input.name} (输入)`,
            value: `{{${node.id}.${input.name}}}`,
          })
        })
      }
    })
    return vars
  }, [nodes])

  // 初始化值
  useEffect(() => {
    if (value) {
      if (typeof value === 'string' && value.startsWith('{{') && value.endsWith('}}')) {
        setInputType('variable')
        setSelectedVariable(value)
      } else {
        setInputType('value')
        setInputValue(value)
      }
    }
  }, [value])

  const handleTypeChange = (type: 'value' | 'variable') => {
    setInputType(type)
    if (type === 'value') {
      setSelectedVariable('')
      onChange?.(inputValue)
    } else {
      setInputValue('')
      onChange?.(selectedVariable)
    }
  }

  const handleValueChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    setInputValue(e.target.value)
    onChange?.(e.target.value)
  }

  const handleVariableChange = (val: string) => {
    setSelectedVariable(val)
    onChange?.(val)
  }

  return (
    <div>
      <div style={{ marginBottom: 4 }}>
        <Radio.Group size="small" value={inputType} onChange={(e) => handleTypeChange(e.target.value)}>
          <Radio.Button value="value">直接输入</Radio.Button>
          <Radio.Button value="variable">变量引用</Radio.Button>
        </Radio.Group>
      </div>
      {inputType === 'value' ? (
        <Input
          placeholder={`请输入${param.name}`}
          value={inputValue}
          onChange={handleValueChange}
        />
      ) : (
        <Select
          style={{ width: '100%' }}
          className={styles.variableSelect}
          placeholder="选择节点输出变量"
          value={selectedVariable || undefined}
          onChange={handleVariableChange}
          showSearch
          optionFilterProp="children"
          suffixIcon={<DownOutlined style={{ fontSize: 12, color: '#999' }} />}
          notFoundContent={<span style={{ color: '#999' }}>暂无可用变量</span>}
          allowClear
        >
          {availableVariables.length > 0 ? (
            availableVariables.map(v => (
              <Option key={v.value} value={v.value} title={v.value}>
                {v.label}
              </Option>
            ))
          ) : (
            <Option value="" disabled>
              暂无可用变量
            </Option>
          )}
        </Select>
      )}
    </div>
  )
}
const { TextArea } = Input
const { Option } = Select

// 节点类型定义
const nodeTypes = [
  {
    type: 'start',
    label: '开始',
    icon: <HomeOutlined />,
    color: '#1890ff',
    bgColor: '#e6f4ff',
    borderColor: '#91d5ff',
    description: '工作流的起始节点',
    category: '基础节点',
  },
  {
    type: 'end',
    label: '结束',
    icon: <FlagOutlined />,
    color: '#722ed1',
    bgColor: '#f6f0ff',
    borderColor: '#d3adf7',
    description: '工作流的结束节点',
    category: '基础节点',
  },
  {
    type: 'llm',
    label: '大模型',
    icon: <MessageOutlined />,
    color: '#52c41a',
    bgColor: '#f6ffed',
    borderColor: '#b7eb8f',
    description: '调用AI大模型进行推理',
    category: 'AI能力',
  },
  {
    type: 'knowledge',
    label: '知识库检索',
    icon: <DatabaseOutlined />,
    color: '#faad14',
    bgColor: '#fffbe6',
    borderColor: '#ffe58f',
    description: '从知识库检索相关信息',
    category: 'AI能力',
  },
  {
    type: 'process_knowledge',
 label: '工艺知识检索',
 icon: <DatabaseOutlined />,
 color: '#fa8c16',
 bgColor: '#fff7e6',
 borderColor: '#ffd591',
 description: '检索工艺文档与参数知识',
 category: 'AI能力',
 },
 {
 type: 'query_rewrite',
    label: '查询改写',
    icon: <ThunderboltOutlined />,
    color: '#fa8c16',
    bgColor: '#fff7e6',
    borderColor: '#ffd591',
    description: '改写用户查询以提高检索效果',
    category: 'AI能力',
  },
  {
    type: 'tool',
    label: '工具调用',
    icon: <ToolOutlined />,
    color: '#13c2c2',
    bgColor: '#e6fffb',
    borderColor: '#87e8de',
    description: '调用外部工具或API',
    category: '工具节点',
  },
  {
    type: 'http',
    label: 'HTTP请求',
    icon: <ApiOutlined />,
    color: '#1890ff',
    bgColor: '#e6f7ff',
    borderColor: '#91d5ff',
    description: '发送HTTP请求获取数据',
    category: '工具节点',
  },
  {
    type: 'code',
    label: '代码执行',
    icon: <PlayCircleOutlined />,
    color: '#722ed1',
    bgColor: '#f9f0ff',
    borderColor: '#d3adf7',
    description: '执行JavaScript/Python代码',
    category: '工具节点',
  },
  {
    type: 'variable_aggregate',
    label: '变量聚合',
    icon: <DownOutlined />,
    color: '#13c2c2',
    bgColor: '#e6fffb',
    borderColor: '#87e8de',
    description: '聚合多个变量为一个输出',
    category: '工具节点',
  },
  {
    type: 'condition',
    label: '条件分支',
    icon: <ForkOutlined />,
    color: '#eb2f96',
    bgColor: '#fff0f6',
    borderColor: '#ffadd2',
    description: '根据条件进行分支判断',
    category: '逻辑节点',
  },
  {
    type: 'error',
    label: '错误处理',
    icon: <WarningOutlined />,
    color: '#ff4d4f',
    bgColor: '#fff1f0',
    borderColor: '#ffa39e',
    description: '捕获和处理节点执行错误',
    category: '逻辑节点',
  },
  {
    type: 'loop',
    label: '循环',
    icon: <SyncOutlined />,
    color: '#722ed1',
    bgColor: '#f9f0ff',
    borderColor: '#d3adf7',
    description: '重复执行一组节点',
    category: '逻辑节点',
  },
  {
    type: 'agent',
    label: '智能体',
    icon: <RobotOutlined />,
    color: '#2f54eb',
    bgColor: '#f0f5ff',
    borderColor: '#adc6ff',
    description: '自主决策的智能体节点',
    category: 'AI能力',
  },
  {
    type: 'humanApproval',
    label: '人工审批',
    icon: <UserOutlined />,
    color: '#fa8c16',
    bgColor: '#fff7e6',
    borderColor: '#ffd591',
    description: '暂停工作流等待人工审批',
    category: '流程控制',
  },
]

// 自定义节点组件
const CustomNode = ({ data, selected }: any) => {
  const nodeType = nodeTypes.find((t) => t.type === data.type)
  
  // 获取执行状态
  const executionStatus = data.executionStatus || 'pending'
  
  // 状态对应的颜色和图标
  const getStatusStyle = () => {
    switch (executionStatus) {
      case 'running':
        return { 
          borderColor: '#1890ff', 
          backgroundColor: '#e6f7ff',
          icon: <SyncOutlined spin style={{ color: '#1890ff' }} />,
          label: '执行中'
        }
      case 'success':
        return { 
          borderColor: '#52c41a', 
          backgroundColor: '#f6ffed',
          icon: <span style={{ color: '#52c41a' }}>✓</span>,
          label: '成功'
        }
      case 'error':
        return { 
          borderColor: '#ff4d4f', 
          backgroundColor: '#fff1f0',
          icon: <span style={{ color: '#ff4d4f' }}>✗</span>,
          label: '失败'
        }
      default:
        return null
    }
  }
  
  const statusStyle = getStatusStyle()
  
  return (
    <div 
      className={`${styles.customNode} ${selected ? styles.selected : ''}`}
      style={{
        borderColor: statusStyle?.borderColor || nodeType?.borderColor,
        backgroundColor: statusStyle?.backgroundColor,
        boxShadow: executionStatus === 'running' ? '0 0 10px rgba(24, 144, 255, 0.3)' : undefined,
        transition: 'all 0.3s ease',
      }}
    >
      {/* 执行状态指示器 */}
      {statusStyle && (
        <div style={{
          position: 'absolute',
          top: -8,
          right: -8,
          width: 24,
          height: 24,
          borderRadius: '50%',
          backgroundColor: '#fff',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          border: `2px solid ${statusStyle.borderColor}`,
          fontSize: 12,
          zIndex: 10,
        }}>
          {statusStyle.icon}
        </div>
      )}
      
      <div 
        className={styles.nodeHeader}
        style={{ backgroundColor: nodeType?.bgColor }}
      >
        <div className={styles.nodeIcon} style={{ color: nodeType?.color }}>
          {nodeType?.icon}
        </div>
        <div className={styles.nodeTitle}>{data.name || nodeType?.label}</div>
        {/* 只有当名称和类型标签不同时才显示类型标签 */}
        {data.name && data.name !== nodeType?.label && (
          <div className={styles.nodeTypeTag} style={{ backgroundColor: nodeType?.bgColor, color: nodeType?.color }}>
            {nodeType?.label}
          </div>
        )}
      </div>
      {data.description && data.description !== data.name && (
        <div className={styles.nodeDesc}>{data.description}</div>
      )}
      {data.inputs && data.inputs.length > 0 && (
        <div className={styles.nodeSection}>
          <div className={styles.nodeSectionTitle}>
            <span>输入</span>
          </div>
          {data.inputs.map((input: any, idx: number) => (
            <div key={idx} className={styles.nodeField}>
              <span className={styles.fieldName}>{input.name}</span>
              <span className={styles.fieldType}>{input.type}</span>
              <span className={styles.fieldValue}>{input.value || '-'}</span>
            </div>
          ))}
        </div>
      )}
      {data.outputs && data.outputs.length > 0 && (
        <div className={styles.nodeSection}>
          <div className={styles.nodeSectionTitle}>
            <span>输出</span>
          </div>
          {data.outputs.map((output: any, idx: number) => (
            <div key={idx} className={styles.nodeField}>
              <span className={styles.fieldName}>{output.name}</span>
              <span className={styles.fieldType}>{output.type}</span>
            </div>
          ))}
        </div>
      )}
      
      {/* React Flow 连接点 */}
      <Handle
        type="target"
        position={Position.Left}
        id="input"
        className={styles.handle}
      />
      
      {/* 动态输出端口 */}
      {data.type === 'condition' && data.branches && data.branches.length > 0 ? (
        data.branches.map((branch: any, idx: number) => (
          <Handle
            key={branch.id || idx}
            type="source"
            position={Position.Right}
            id={branch.id}
            className={`${styles.handle} ${styles.handleBranch}`}
            style={{
              top: `${Math.max(20, Math.min(80, 20 + idx * 30))}%`
            }}
          />
        ))
      ) : (
        <Handle
          type="source"
          position={Position.Right}
          id="output"
          className={styles.handle}
        />
      )}
    </div>
  )
}

// 注册自定义节点
const nodeComponents = {
  custom: CustomNode,
}

const WorkflowDesignerNew = () => {
  const { id: workflowId } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const reactFlowWrapper = useRef<HTMLDivElement>(null)
  const [nodes, setNodes, onNodesChange] = useNodesState([])
  const [edges, setEdges, onEdgesChange] = useEdgesState([])
  const [workflow, setWorkflow] = useState<Workflow | null>(null)
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [selectedNode, setSelectedNode] = useState<Node | null>(null)
  const [selectedEdge, setSelectedEdge] = useState<Edge | null>(null)
  const [isConfigOpen, setIsConfigOpen] = useState(false)
  const [installedPlugins, setInstalledPlugins] = useState<any[]>([])
  const [loadingPlugins, setLoadingPlugins] = useState(false)
  const [selectedPlugin, setSelectedPlugin] = useState<any>(null)
  const [toolParameters, setToolParameters] = useState<any[]>([])
  const [knowledgeBases, setKnowledgeBases] = useState<any[]>([])
  const [loadingKnowledgeBases, setLoadingKnowledgeBases] = useState(false)
  const [promptTemplates, setPromptTemplates] = useState<any[]>([])
  const [loadingPromptTemplates, setLoadingPromptTemplates] = useState(false)
  const [selectedSubmitMethods, setSelectedSubmitMethods] = useState<string[]>(['webapp'])
  const [nodeForm] = Form.useForm()
  const { project } = useReactFlow()

  // 加载已安装的插件
const loadInstalledPlugins = async () => {
    console.log('开始加载已安装插件列表...')
    setLoadingPlugins(true)
    try {
      const response: any = await pluginApi.getPlugins()
      console.log('获取到的插件数据:', response)
      console.log('响应数据类型:', typeof response)
      console.log('响应数据结构:', Object.keys(response || {}))
      
      // 检查数据结构，提取插件列表
      let plugins = []
      if (Array.isArray(response)) {
        plugins = response
      } else if (response && typeof response === 'object') {
        plugins = response.content || response.data || response.items || []
      }
      
      console.log('提取的插件列表:', plugins)
      console.log('插件数量:', plugins.length)
      setInstalledPlugins(plugins)
      console.log('已安装插件列表已更新，数量:', plugins.length)
    } catch (error) {
      console.error('获取已安装插件失败:', error)
      setInstalledPlugins([])
    } finally {
      setLoadingPlugins(false)
    }
  }

  // 加载知识库列表
  const loadKnowledgeBases = async () => {
    console.log('开始加载知识库列表...')
    setLoadingKnowledgeBases(true)
    try {
      const response = await fetch('/api/knowledge-bases', {
        headers: {
          'X-User-Id': useAuthStore.getState().user?.id || '',
        },
      })
      const data = await response.json()
      console.log('获取到的知识库数据:', data)
      
      let kbList = []
      if (Array.isArray(data)) {
        kbList = data
      } else if (data && typeof data === 'object') {
        kbList = data.content || data.data || data.items || data.records || []
      }
      
      setKnowledgeBases(kbList)
      console.log('知识库列表:', kbList)
    } catch (error) {
      console.error('加载知识库列表失败:', error)
      setKnowledgeBases([])
    } finally {
      setLoadingKnowledgeBases(false)
    }
  }

  // 加载 Prompt 模板列表
  const loadPromptTemplates = async () => {
    setLoadingPromptTemplates(true)
    try {
      const response = await promptApi.list(0, 100)
      setPromptTemplates(response.list || response.content || [])
    } catch (error) {
      console.error('加载 Prompt 模板列表失败:', error)
      setPromptTemplates([])
    } finally {
      setLoadingPromptTemplates(false)
    }
  }

  // 解析工具参数定义
  const parseToolParameters = (plugin: any) => {
    console.log('解析工具参数定义:', plugin)
    const parameters: any[] = []
    
    try {
      // 特殊处理：高德IP归属地查询插件
      if (plugin.name && plugin.name.includes('高德') && plugin.name.includes('IP')) {
        console.log('检测到高德IP归属地查询插件，使用预定义参数')
        parameters.push({
          name: 'key',
          in: 'query',
          description: '高德开放平台API Key，从高德开放平台获取',
          required: true,
          type: 'string',
        })
        parameters.push({
          name: 'ip',
          in: 'body',
          description: '要查询的IP地址，如 114.247.50.2',
          required: true,
          type: 'string',
        })
        setToolParameters(parameters)
        return
      }
      
      // 从 openapiSchema 中解析参数
      const openapiSchema = plugin.openapiSchema || plugin.openapi_schema
      if (openapiSchema) {
        const schema = typeof openapiSchema === 'string' ? JSON.parse(openapiSchema) : openapiSchema
        console.log('OpenAPI Schema:', schema)
        
        // 解析 paths 中的参数
        if (schema.paths) {
          Object.values(schema.paths).forEach((pathItem: any) => {
            Object.values(pathItem).forEach((operation: any) => {
              // 解析 parameters (query/path/header参数)
              if (operation.parameters && Array.isArray(operation.parameters)) {
                operation.parameters.forEach((param: any) => {
                  parameters.push({
                    name: param.name,
                    in: param.in || 'query',
                    description: param.description || '',
                    required: param.required || false,
                    type: param.schema?.type || 'string',
                  })
                })
              }
              
              // 解析 requestBody (body参数)
              if (operation.requestBody) {
                const content = operation.requestBody.content
                if (content) {
                  // 处理 application/json
                  if (content['application/json']) {
                    const jsonSchema = content['application/json'].schema
                    if (jsonSchema && jsonSchema.properties) {
                      Object.entries(jsonSchema.properties).forEach(([name, prop]: [string, any]) => {
                        parameters.push({
                          name: name,
                          in: 'body',
                          description: prop.description || '',
                          required: jsonSchema.required?.includes(name) || false,
                          type: prop.type || 'string',
                        })
                      })
                    }
                  }
                  // 处理其他 content-type
                  Object.entries(content).forEach(([contentType, mediaType]: [string, any]) => {
                    if (contentType !== 'application/json' && mediaType.schema && mediaType.schema.properties) {
                      Object.entries(mediaType.schema.properties).forEach(([name, prop]: [string, any]) => {
                        // 避免重复添加
                        if (!parameters.find(p => p.name === name)) {
                          parameters.push({
                            name: name,
                            in: 'body',
                            description: prop.description || '',
                            required: mediaType.schema.required?.includes(name) || false,
                            type: prop.type || 'string',
                          })
                        }
                      })
                    }
                  })
                }
              }
            })
          })
        }
        
        // 检查 servers 中是否有需要认证的参数
        if (schema.servers && Array.isArray(schema.servers)) {
          schema.servers.forEach((server: any) => {
            if (server.variables) {
              Object.entries(server.variables).forEach(([name, variable]: [string, any]) => {
                if (!parameters.find(p => p.name === name)) {
                  parameters.push({
                    name: name,
                    in: 'server',
                    description: variable.description || '服务器变量',
                    required: !!variable.default,
                    type: 'string',
                    default: variable.default,
                  })
                }
              })
            }
          })
        }
      }
      
      // 如果 openapiSchema 没有参数，尝试从 tools 中解析
      if (parameters.length === 0 && plugin.tools) {
        const tools = typeof plugin.tools === 'string' ? JSON.parse(plugin.tools) : plugin.tools
        console.log('Tools定义:', tools)
        
        if (Array.isArray(tools) && tools.length > 0) {
          const firstTool = tools[0]
          // 从 inputSchema 解析参数
          if (firstTool.inputSchema && firstTool.inputSchema.properties) {
            Object.entries(firstTool.inputSchema.properties).forEach(([name, prop]: [string, any]) => {
              // 处理嵌套的 body 属性
              if (name === 'body' && prop.properties) {
                Object.entries(prop.properties).forEach(([bodyName, bodyProp]: [string, any]) => {
                  parameters.push({
                    name: bodyName,
                    in: 'body',
                    description: bodyProp.description || '',
                    required: prop.required?.includes(bodyName) || false,
                    type: bodyProp.type || 'string',
                  })
                })
              } else {
                parameters.push({
                  name: name,
                  in: 'body',
                  description: prop.description || '',
                  required: firstTool.inputSchema.required?.includes(name) || false,
                  type: prop.type || 'string',
                })
              }
            })
          }
        }
      }
    } catch (e) {
      console.error('解析工具参数失败:', e)
    }
    
    console.log('解析到的参数列表:', parameters)
    setToolParameters(parameters)
  }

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
          data: { 
            type: 'start', 
            name: '开始', 
            description: '工作流开始',
            inputs: [],
            outputs: [{ name: 'output', type: 'any' }],
          },
        },
        {
          id: 'end',
          type: 'custom',
          position: { x: 500, y: 200 },
          data: { 
            type: 'end', 
            name: '结束', 
            description: '工作流结束',
            inputs: [{ name: 'input', type: 'any' }],
            outputs: [],
          },
        },
      ])
      setEdges([{
        id: 'start-end',
        source: 'start',
        target: 'end',
        animated: true,
        type: 'smoothstep',
        markerEnd: {
          type: MarkerType.ArrowClosed,
        },
      }])
    }
    
    // 加载已安装的插件
    console.log('工作流设计器初始化，开始加载插件列表')
    loadInstalledPlugins()
  }, [workflowId])

  const loadWorkflow = async (id: string) => {
    setLoading(true)
    try {
      const response = await workflowApi.getWorkflow(id)
      setWorkflow(response)
      
      // 解析 definition，支持字符串和对象两种格式
      let definition: any = response.definition || response
      if (typeof definition === 'string') {
        try {
          definition = JSON.parse(definition)
        } catch (e) {
          definition = { nodes: [], edges: [] }
        }
      }
      const workflowNodes = definition.nodes || []
      const workflowEdges = definition.edges || []
      
      // 转换后端数据为ReactFlow格式
      const flowNodes = workflowNodes.map((n: any) => {
        // 合并 config 到 data.config（后端数据结构：n.config，前端期望：n.data.config）
        const nodeConfig = n.config || n.data?.config || {}
        
        // 对于开始节点，从 config.inputFields 获取输入参数定义
        let inputs = n.data?.inputs || []
        if (n.type === 'start' && nodeConfig.inputFields) {
          inputs = nodeConfig.inputFields
        }
        
        // 对于其他节点，设置默认输入
        if (n.type !== 'start' && n.type !== 'end' && inputs.length === 0) {
          inputs = [{ name: 'input', type: 'any' }]
        }
        
        // 获取输出
        let outputs = n.data?.outputs || []
        if (n.type === 'end') {
          outputs = []
        } else if (outputs.length === 0) {
          outputs = [{ name: 'output', type: 'any' }]
        }
        
        return {
          id: n.id,
          type: 'custom',
          position: { 
            x: Array.isArray(n.position) ? n.position[0] : n.position?.x || 0, 
            y: Array.isArray(n.position) ? n.position[1] : n.position?.y || 0,
          },
          data: {
            ...n.data,
            type: n.type,
            name: n.name || n.data?.name,
            description: n.description || n.data?.description || '',
            inputs,
            outputs,
            config: nodeConfig,
          },
        }
      })
      
      const flowEdges = workflowEdges.map((e: any) => ({
        id: e.id,
        source: e.source,
        target: e.target,
        sourceHandle: e.sourceHandle,
        targetHandle: e.targetHandle,
        animated: true,
        type: 'smoothstep',
        markerEnd: {
          type: MarkerType.ArrowClosed,
        },
        selectable: true,
        deletable: true,
        style: {
          strokeWidth: 2,
          stroke: '#b1b1b7',
        },
      }))
      
      // 自动修复条件分支节点的边连接
      const fixedEdges = flowEdges.map((edge: any) => {
        const sourceNode = flowNodes.find((n: any) => n.id === edge.source)
        if (sourceNode && sourceNode.data.type === 'condition' && edge.sourceHandle) {
          const branches = sourceNode.data.branches as any[]
          if (branches && branches.length > 0) {
            // 检查 sourceHandle 是否在 branches 中
            const branchExists = branches.some((b: any) => b.id === edge.sourceHandle)
            
            if (!branchExists) {
              console.log(`自动修复边: ${edge.id}, sourceHandle: ${edge.sourceHandle}`)
              console.log('节点分支列表:', branches.map((b: any) => b.id))
              
              // 方法1：从边ID中提取分支ID
              if (edge.id && edge.id.startsWith('reactflow_edge-')) {
                const nodeId = sourceNode.id
                if (edge.id.startsWith('reactflow_edge-' + nodeId)) {
                  const remaining = edge.id.substring(('reactflow_edge-' + nodeId).length)
                  const dashIdx = remaining.indexOf('-')
                  const extractedBranchId = dashIdx > 0 ? remaining.substring(0, dashIdx) : remaining
                  const matchingBranch = branches.find((b: any) => b.id === extractedBranchId)
                  if (matchingBranch) {
                    console.log(`从边ID提取分支ID成功: ${extractedBranchId}`)
                    return { ...edge, sourceHandle: extractedBranchId }
                  }
                }
              }
              
              // 方法2：根据索引匹配
              const handleIndex = parseInt(edge.sourceHandle.split('_').pop() || '0')
              if (!isNaN(handleIndex) && branches[handleIndex]) {
                console.log(`根据索引匹配分支ID: ${branches[handleIndex].id}`)
                return { ...edge, sourceHandle: branches[handleIndex].id }
              }
              
              // 方法3：使用第一个分支
              console.log(`使用第一个分支ID: ${branches[0].id}`)
              return { ...edge, sourceHandle: branches[0].id }
            }
          }
        }
        return edge
      })
      
      setNodes(flowNodes)
      setEdges(fixedEdges)
    } catch (error) {
      console.error('加载工作流失败:', error)
      message.error('加载工作流失败')
    } finally {
      setLoading(false)
    }
  }

  const onConnect = useCallback(
    (params: Connection) => {
      console.log('连接边:', params)
      console.log('源节点ID:', params.source, '源Handle:', params.sourceHandle)
      console.log('目标节点ID:', params.target, '目标Handle:', params.targetHandle)
      
      const newEdge = addEdge({
        ...params,
        animated: true,
        type: 'smoothstep',
        markerEnd: {
          type: MarkerType.ArrowClosed,
        },
        style: {
          strokeWidth: 2,
          stroke: '#b1b1b7',
        },
      } as any, edges)
      
      setEdges(newEdge)
      console.log('边已添加，当前所有边:', newEdge)
    },
    [setEdges, edges]
  )

  const onEdgesDelete = useCallback((deleted: Edge[]) => {
    message.success(`已删除 ${deleted.length} 条连线`)
  }, [])

  const onNodesDelete = useCallback((deleted: Node[]) => {
    message.success(`已删除 ${deleted.length} 个节点`)
    if (selectedNode && deleted.some(n => n.id === selectedNode.id)) {
      setSelectedNode(null)
      setIsConfigOpen(false)
    }
  }, [selectedNode])

  const onEdgeClick = useCallback((_: React.MouseEvent, edge: Edge) => {
    // 取消之前选中的边的样式
    setEdges((eds) => eds.map((e) => {
      if (selectedEdge && e.id === selectedEdge.id) {
        return { ...e, style: { strokeWidth: 2, stroke: '#b1b1b7' } }
      }
      return e
    }))
    
    // 高亮选中的边
    setEdges((eds) => eds.map((e) => {
      if (e.id === edge.id) {
        return { ...e, style: { strokeWidth: 3, stroke: '#1890ff' } }
      }
      return e
    }))
    
    setSelectedEdge(edge)
    setSelectedNode(null)
    setIsConfigOpen(false)
  }, [selectedEdge, setEdges])

  const onPaneClick = useCallback(() => {
    // 取消选中的边的样式
    if (selectedEdge) {
      setEdges((eds) => eds.map((e) => {
        if (e.id === selectedEdge.id) {
          return { ...e, style: { strokeWidth: 2, stroke: '#b1b1b7' } }
        }
        return e
      }))
    }
    
    setSelectedNode(null)
    setSelectedEdge(null)
    setIsConfigOpen(false)
  }, [selectedEdge, setEdges])

  const onNodeClick = (_: React.MouseEvent, node: Node) => {
    setSelectedNode(node)
    
    // 准备表单初始值
    const formValues: any = {
      name: node.data.name,
      description: node.data.description,
      ...node.data.config,
    }
    
    // 如果是开始节点，处理输入参数
    if (node.data.type === 'start') {
      // 从 config.inputFields 或 inputs 获取输入参数
      formValues.inputFields = node.data.config?.inputFields || node.data.inputs || []
      if (formValues.inputFields.length === 0) {
        formValues.inputFields = [{ name: 'query', type: 'string', required: true, description: '用户输入的查询内容' }]
      }
    }
    
    // 如果是工具节点，处理参数
    if (node.data.type === 'tool') {
      console.log('打开工具节点配置，重新加载插件列表')
      loadInstalledPlugins()
      
      // 解析 toolParams JSON字符串为 toolParamsMap
      if (node.data.config?.toolParams) {
        try {
          formValues.toolParamsMap = JSON.parse(node.data.config.toolParams)
        } catch (e) {
          console.error('解析toolParams失败:', e)
        }
      }
      
      // 设置选中的插件信息
      const toolId = node.data.config?.toolId
      if (toolId && installedPlugins.length > 0) {
        const plugin = installedPlugins.find((p: any) => p.id === toolId)
        if (plugin) {
          setSelectedPlugin(plugin)
          parseToolParameters(plugin)
        }
      }
    }
    
    nodeForm.setFieldsValue(formValues)
    setIsConfigOpen(true)
  }

  const onDragOver = useCallback((event: React.DragEvent) => {
    event.preventDefault()
    event.dataTransfer.dropEffect = 'move'
  }, [])

  // 按节点类型返回预定义的输出字段
  const getNodeOutputs = (type: string) => {
    switch (type) {
      case 'start':       return [{ name: 'query', type: 'String' }]
      case 'end':         return []
      case 'llm':         return [{ name: 'output', type: 'String' }]
      case 'knowledge':   return [{ name: 'context', type: 'String' }, { name: 'results', type: 'Array' }, { name: 'resultCount', type: 'Number' }]
      case 'process_knowledge': return [{ name: 'context', type: 'String' }, { name: 'results', type: 'Array' }, { name: 'resultCount', type: 'Number' }]
      case 'tool':        return [{ name: 'output', type: 'any' }, { name: 'result', type: 'any' }]
      case 'http':        return [{ name: 'body', type: 'any' }, { name: 'statusCode', type: 'Number' }]
      case 'code':        return [{ name: 'output', type: 'any' }]
      case 'condition':   return []
      default:            return [{ name: 'output', type: 'any' }]
    }
  }

  const onDrop = useCallback(
    (event: React.DragEvent) => {
      event.preventDefault()

      const nodeType = event.dataTransfer.getData('application/reactflow')
      if (!nodeType || !reactFlowWrapper.current) return

      const reactFlowBounds = reactFlowWrapper.current.getBoundingClientRect()
      const position = project({
        x: event.clientX - reactFlowBounds.left,
        y: event.clientY - reactFlowBounds.top,
      })

      const newNodeType = nodeTypes.find((t) => t.type === nodeType)
      if (!newNodeType) return

      const nodeId = `${nodeType}_${Date.now()}`
      const newNode: Node = {
        id: nodeId,
        type: 'custom',
        position,
        data: {
          type: nodeType,
          name: newNodeType.label,
          description: newNodeType.description,
          inputs: nodeType === 'start' 
            ? [{ name: 'query', type: 'String', required: true, description: '用户输入的查询内容' }]
            : [{ name: 'input', type: 'any' }],
          outputs: getNodeOutputs(nodeType),
          config: {},
          // 条件分支节点默认配置
          branches: nodeType === 'condition' ? [
            { id: `branch_${nodeId}_0`, name: '分支1', condition: '{{query}} == "yes"', default: false },
            { id: `branch_${nodeId}_1`, name: '分支2', condition: '{{query}} == "no"', default: true },
          ] : [],
        },
      }

      setNodes((nds) => [...nds, newNode])
      message.success(`已添加${newNodeType.label}节点`)
    },
    [project, setNodes]
  )

  const handleAddNode = (type: string) => {
    const nodeType = nodeTypes.find((t) => t.type === type)
    if (!nodeType) return

    const nodeId = `${type}_${Date.now()}`
    const newNode: Node = {
      id: nodeId,
      type: 'custom',
      position: { x: 400, y: 200 },
      data: {
        type,
        name: nodeType.label,
        description: nodeType.description,
        inputs: type === 'start' 
          ? [{ name: 'query', type: 'String', required: true, description: '用户输入的查询内容' }]
          : [{ name: 'input', type: 'any' }],
        outputs: getNodeOutputs(type),
        config: {},
        // 条件分支节点默认配置
        branches: type === 'condition' ? [
          { id: `branch_${nodeId}_0`, name: '分支1', condition: '{{query}} == "yes"', default: false },
          { id: `branch_${nodeId}_1`, name: '分支2', condition: '{{query}} == "no"', default: true },
        ] : [],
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

  const handleDeleteEdge = () => {
    if (!selectedEdge) return
    setEdges((eds) => eds.filter((e) => e.id !== selectedEdge.id))
    setSelectedEdge(null)
    message.success('连线已删除')
  }

  const fixConditionEdges = () => {
    console.log('开始修复条件分支节点的边连接...')
    
    // 找到所有条件分支节点
    const conditionNodes = nodes.filter(n => n.data.type === 'condition')
    console.log('找到条件分支节点数量:', conditionNodes.length)
    
    if (conditionNodes.length === 0) {
      message.info('没有找到条件分支节点')
      return
    }
    
    let fixedCount = 0
    
    // 更新相关边的 sourceHandle
    const updatedEdges = edges.map((edge) => {
      // 检查边的源节点是否是条件分支节点
      const sourceNode = conditionNodes.find(n => n.id === edge.source)
      
      if (sourceNode && sourceNode.data.branches && edge.sourceHandle) {
        const branches = sourceNode.data.branches as any[]
        
        // 检查 sourceHandle 是否存在于 branches 中
        const branchExists = branches.some((b: any) => b.id === edge.sourceHandle)
        
        if (!branchExists) {
          console.log(`发现不匹配的边: ${edge.id}, sourceHandle: ${edge.sourceHandle}`)
          console.log('当前分支列表:', branches.map((b: any) => b.id))
          console.log('边ID:', edge.id)
          
          // 方法1：从边ID中提取分支ID
          let newSourceHandle = null
          if (edge.id && edge.id.startsWith('reactflow_edge-')) {
            const nodeId = sourceNode.id
            if (edge.id.startsWith('reactflow_edge-' + nodeId)) {
              newSourceHandle = edge.id.substring('reactflow_edge-'.length + nodeId.length)
              console.log(`从边ID提取的分支ID: ${newSourceHandle}`)
            }
          }
          
          // 方法2：如果提取失败，尝试根据索引匹配
          if (!newSourceHandle) {
            const handleIndex = parseInt(edge.sourceHandle.split('_').pop() || '0')
            if (!isNaN(handleIndex) && branches[handleIndex]) {
              newSourceHandle = branches[handleIndex].id
              console.log(`根据索引匹配的分支ID: ${newSourceHandle}`)
            }
          }
          
          if (newSourceHandle) {
            console.log(`修复边: ${edge.id}, 从 ${edge.sourceHandle} 改为 ${newSourceHandle}`)
            fixedCount++
            return { ...edge, sourceHandle: newSourceHandle }
          }
        }
      }
      
      return edge
    })
    
    if (fixedCount > 0) {
      setEdges(updatedEdges)
      message.success(`已修复 ${fixedCount} 条边连接`)
      console.log('修复后的边:', updatedEdges.filter(e => e.sourceHandle))
    } else {
      message.info('所有边连接都正常，无需修复')
    }
  }

  const handleSaveNodeConfig = (values: any) => {
    if (!selectedNode) return
    
    // 基础配置
    const config = { ...values }
    
    // 对于开始节点，处理输入参数
    if (selectedNode.data.type === 'start') {
      // inputFields 会在 Form.List 中自动收集
      // 同时更新 inputs 字段以便调试面板使用
      const inputs = (values.inputFields || []).map((field: any) => ({
        name: field.name,
        type: field.type,
        required: field.required,
        description: field.description,
      }))
      
      const nodeData = {
        ...selectedNode.data,
        name: values.name,
        description: values.description,
        inputs,
        config: {
          inputFields: values.inputFields || [],
        },
      }
      
      setNodes((nds) =>
        nds.map((n) =>
          n.id === selectedNode.id
            ? { ...n, data: nodeData }
            : n
        )
      )
      setIsConfigOpen(false)
      message.success('节点配置已保存')
      return
    }
    
    // 对于条件分支节点，将 branches 提取到 data 根级别
    const nodeData = {
      ...selectedNode.data,
      name: values.name,
      description: values.description,
      config: { ...values },
    }
    
    // 如果是工具调用节点，处理参数
    if (selectedNode.data.type === 'tool') {
      // 如果有 toolParamsMap，转换为 toolParams JSON字符串
      if (values.toolParamsMap) {
        nodeData.config.toolParams = JSON.stringify(values.toolParamsMap)
        delete nodeData.config.toolParamsMap
      }
    }
    
    // 如果是条件分支节点，将 branches 放在 data 根级别
    if (selectedNode.data.type === 'condition' && values.branches) {
      // 保留原有的分支 ID，只更新配置
      const oldBranches = selectedNode.data.branches || []
      const newBranches = values.branches
      
      // 如果长度相同，保留原有 ID
      if (oldBranches.length === newBranches.length) {
        nodeData.branches = newBranches.map((newBranch: any, index: number) => ({
          ...newBranch,
          id: oldBranches[index]?.id || newBranch.id
        }))
      } else {
        // 如果长度不同，使用新的分支 ID，并更新相关边连接
        nodeData.branches = newBranches
        
        // 更新相关边的 sourceHandle
        const updatedEdges = edges.map((edge) => {
          if (edge.source === selectedNode.id && edge.sourceHandle) {
            // 找到对应的旧分支
            const oldBranchIndex = oldBranches.findIndex((b: any) => b.id === edge.sourceHandle)
            if (oldBranchIndex >= 0 && newBranches[oldBranchIndex]) {
              return {
                ...edge,
                sourceHandle: newBranches[oldBranchIndex].id
              }
            }
          }
          return edge
        })
        
        if (JSON.stringify(edges) !== JSON.stringify(updatedEdges)) {
          setEdges(updatedEdges)
          console.log('已更新边连接的 sourceHandle')
        }
      }
    }
    
    console.log('保存节点配置:', nodeData)
    
    setNodes((nds) =>
      nds.map((n) =>
        n.id === selectedNode.id
          ? { ...n, data: nodeData }
          : n
      )
    )
    setIsConfigOpen(false)
    message.success('节点配置已保存')
  }

  const handleSaveWorkflow = async () => {
    setSaving(true)
    try {
      console.log('准备保存工作流...')
      console.log('当前节点数量:', nodes.length)
      console.log('当前边数量:', edges.length)
      
      // 修复条件分支节点的边连接
      const fixedEdges = edges.map((edge) => {
        // 检查是否是条件分支节点的边
        const sourceNode = nodes.find(n => n.id === edge.source)
        if (sourceNode && sourceNode.data.type === 'condition' && edge.sourceHandle) {
          const branches = sourceNode.data.branches as any[]
          if (branches && branches.length > 0) {
            // 检查 sourceHandle 是否在 branches 中
            const branchExists = branches.some((b: any) => b.id === edge.sourceHandle)
            
            if (!branchExists) {
              // 尝试从边ID中提取正确的分支ID
              if (edge.id && edge.id.startsWith('reactflow_edge-')) {
                const nodeId = sourceNode.id
                if (edge.id.startsWith('reactflow_edge-' + nodeId)) {
                  const extractedBranchId = edge.id.substring('reactflow_edge-'.length + nodeId.length)
                  console.log(`修复边 ${edge.id}: sourceHandle 从 ${edge.sourceHandle} 改为 ${extractedBranchId}`)
                  return { ...edge, sourceHandle: extractedBranchId }
                }
              }
            }
          }
        }
        return edge
      })
      
      edges.forEach((edge, index) => {
        console.log(`边 ${index + 1}:`, {
          id: edge.id,
          source: edge.source,
          sourceHandle: edge.sourceHandle,
          target: edge.target,
          targetHandle: edge.targetHandle,
        })
      })
      
      const workflowData: any = {
        name: workflow?.name || '未命名工作流',
        description: workflow?.description,
        definition: {
          nodes: nodes.map((n) => ({
            id: n.id,
            type: n.data.type,
            position: { x: n.position.x, y: n.position.y },
            data: n.data,
          })),
          edges: fixedEdges.map((e) => ({
            id: e.id,
            source: e.source,
            target: e.target,
            sourceHandle: e.sourceHandle,
            targetHandle: e.targetHandle,
          })),
        },
      }
      
      console.log('保存工作流数据:', JSON.stringify(workflowData, null, 2))
      console.log('节点数量:', nodes.length)
      console.log('边数量:', edges.length)
      
      await workflowApi.updateWorkflow(workflowId!, workflowData)
      message.success('工作流已保存')
      
      // 重新加载工作流以确认保存成功
      await loadWorkflow(workflowId!)
    } catch (error: any) {
      console.error('保存工作流失败:', error)
      console.error('错误详情:', error.response?.data)
      message.error('保存工作流失败: ' + (error.response?.data?.message || error.message))
    } finally {
      setSaving(false)
    }
  }

const [debugVisible, setDebugVisible] = useState(false)
 const [debugLoading, setDebugLoading] = useState(false)
 const [debugInput, setDebugInput] = useState<Record<string, any>>({})
 const [debugOutput, setDebugOutput] = useState<any>(null)
 const [debugActiveTab, setDebugActiveTab] = useState<'input' | 'output' | 'logs'>('input')
 const [nodeExecutionStatus, setNodeExecutionStatus] = useState<Record<string, 'pending' | 'running' | 'success' | 'error'>>({})
 const [isExecuting, setIsExecuting] = useState(false)
 const [executionLogs, setExecutionLogs] = useState<ExecutionLog[]>([])
 const [logsLoading, setLogsLoading] = useState(false)
 const [logsError, setLogsError] = useState<string | null>(null)
 const [currentExecutionId, setCurrentExecutionId] = useState<string | null>(null)

 const getExecutionId = (execution: any): string | null => {
 return execution?.id || execution?.executionId || null
 }

 const loadExecutionLogs = async (executionId: string) => {
 setLogsLoading(true)
 setLogsError(null)
 try {
 const logs = await workflowApi.getExecutionLogs(executionId)
 setExecutionLogs(logs || [])
 } catch (error: any) {
 console.error('获取执行日志失败:', error)
 setExecutionLogs([])
 setLogsError(error?.response?.data?.message || error?.message || '获取执行日志失败')
 } finally {
 setLogsLoading(false)
 }
 }

 const handleRunWorkflow = async () => {
 // 从开始节点提取输入参数
 const startNode = nodes.find(n => n.data.type === 'start')
 if (!startNode) {
 message.warning('工作流缺少开始节点')
 return
 }

 // 如果开始节点没有输入参数，使用默认参数
 const inputs = startNode.data.inputs && startNode.data.inputs.length >0
 ? startNode.data.inputs
 : [{ name: 'query', type: 'String', required: true, description: '用户输入的查询内容' }]

 // 初始化输入参数
 const initialInputs: Record<string, any> = {}
 inputs.forEach((input: any) => {
 initialInputs[input.name] = ''
 })
 setDebugInput(initialInputs)
 setDebugOutput(null)
 setExecutionLogs([])
 setLogsError(null)
 setCurrentExecutionId(null)
 setDebugActiveTab('input')
 setDebugVisible(true)
 }

 const handleStartDebug = async () => {
 setDebugLoading(true)
 setIsExecuting(true)
 setExecutionLogs([])
 setLogsError(null)
 setCurrentExecutionId(null)
setLogsError(null)
 setCurrentExecutionId(null)

 // 重置所有节点状态
 const initialStatus: Record<string, 'pending' | 'running' | 'success' | 'error'> = {}
 nodes.forEach(node => {
 initialStatus[node.id] = 'pending'
 })
 setNodeExecutionStatus(initialStatus)

 try {
 // 标记开始节点为运行中
 const startNode = nodes.find(n => n.data.type === 'start')
 if (startNode) {
 updateNodeStatus(startNode.id, 'running')
 }

 const result = await workflowApi.executeWorkflow(workflowId!, debugInput)

 //解析执行结果中的节点状态
 if (result.nodeStates) {
 Object.entries(result.nodeStates).forEach(([nodeId, state]: [string, any]) => {
 if (state.status === 'completed') {
 updateNodeStatus(nodeId, 'success')
 } else if (state.status === 'failed') {
 updateNodeStatus(nodeId, 'error')
 }
 })
 }

 const executionId = getExecutionId(result)
 if (executionId) {
 setCurrentExecutionId(executionId)
 await loadExecutionLogs(executionId)
 }

 message.success('工作流执行成功')
 setDebugOutput(result)
 setDebugActiveTab('output')

 } catch (error: any) {
 console.error('执行工作流失败:', error)
 message.error('执行工作流失败: ' + (error.response?.data?.message || error.message))

 // 标记所有运行中的节点为错误
 setNodeExecutionStatus(prev => {
 const newStatus = { ...prev }
 Object.keys(newStatus).forEach(nodeId => {
 if (newStatus[nodeId] === 'running') {
 newStatus[nodeId] = 'error'
 }
 })
 return newStatus
 })
 } finally {
 setDebugLoading(false)
 setIsExecuting(false)
 }
 }

 // 更新节点执行状态
 const updateNodeStatus = (nodeId: string, status: 'pending' | 'running' | 'success' | 'error') => {
 setNodeExecutionStatus(prev => ({
 ...prev,
 [nodeId]: status,
 }))

 // 同步更新节点的 data
 setNodes(prevNodes => prevNodes.map(node => {
 if (node.id === nodeId) {
 return {
 ...node,
 data: {
 ...node.data,
 executionStatus: status,
 },
 }
 }
 return node
 }))
 }

const onDragStart = (event: React.DragEvent, nodeType: string) => {
    event.dataTransfer.setData('application/reactflow', nodeType)
    event.dataTransfer.effectAllowed = 'move'
  }

  // 按类别分组节点
  const groupedNodes = nodeTypes.reduce((acc, node) => {
    if (!acc[node.category]) {
      acc[node.category] = []
    }
    acc[node.category].push(node)
    return acc
  }, {} as Record<string, typeof nodeTypes>)

  if (loading) {
    return (
      <div className={styles.loadingContainer}>
        <Spin size="large" />
      </div>
    )
  }

  return (
    <div className={styles.container}>
      {/* 顶部工具栏 */}
      <div className={styles.toolbar}>
        <div className={styles.toolbarLeft}>
          <Button 
            icon={<ArrowLeftOutlined />} 
            onClick={() => navigate('/workflows')}
          >
            返回
          </Button>
          <div className={styles.workflowInfo}>
            <Title level={4} className={styles.workflowName}>
              {workflow?.name || '未命名工作流'}
            </Title>
            <Tag color="default">草稿</Tag>
          </div>
        </div>
        <div className={styles.toolbarRight}>
          <Space>
            <Button 
              icon={<SaveOutlined />} 
              loading={saving}
              onClick={handleSaveWorkflow}
            >
              保存
            </Button>
            <Button 
              type="primary" 
              icon={<PlayCircleOutlined />}
              onClick={handleRunWorkflow}
            >
              调试运行
            </Button>
          </Space>
        </div>
      </div>

      <div className={styles.designer}>
        {/* 左侧节点面板 */}
        <div className={styles.nodePanel}>
          <Title level={5} className={styles.panelTitle}>节点库</Title>
          <div className={styles.nodeList}>
            {Object.entries(groupedNodes).map(([category, nodes]) => (
              <div key={category} className={styles.nodeCategory}>
                <div className={styles.categoryTitle}>{category}</div>
                {nodes.map((node) => (
                  <div
                    key={node.type}
                    className={styles.nodeItem}
                    draggable
                    onDragStart={(event) => onDragStart(event, node.type)}
                    onClick={() => handleAddNode(node.type)}
                  >
                    <div 
                      className={styles.nodeItemIcon}
                      style={{ 
                        backgroundColor: node.bgColor,
                        color: node.color,
                      }}
                    >
                      {node.icon}
                    </div>
                    <div className={styles.nodeItemInfo}>
                      <div className={styles.nodeItemLabel}>{node.label}</div>
                      <div className={styles.nodeItemDesc}>{node.description}</div>
                    </div>
                    <PlusOutlined className={styles.nodeItemAdd} />
                  </div>
                ))}
              </div>
            ))}
          </div>
        </div>

        {/* 中间画布 */}
        <div className={styles.canvas} ref={reactFlowWrapper}>
          <ReactFlow
            nodes={nodes}
            edges={edges}
            onNodesChange={onNodesChange}
            onEdgesChange={onEdgesChange}
            onConnect={onConnect}
            onNodeClick={onNodeClick}
            onEdgeClick={onEdgeClick}
            onPaneClick={onPaneClick}
            onNodeDragStop={(event, node) => {
              console.log('节点位置:', node.position)
            }}
            onDragOver={onDragOver}
            onDrop={onDrop}
            onEdgesDelete={onEdgesDelete}
            onNodesDelete={onNodesDelete}
            nodeTypes={nodeComponents}
            fitView
            deleteKeyCode="Delete"
            elementsSelectable={true}
          >
            <Background color="#aaa" gap={16} />
            <Controls />
            <MiniMap 
              nodeColor={(node) => {
                const nodeType = nodeTypes.find((t) => t.type === node.data.type)
                return nodeType?.color || '#ccc'
              }}
            />
            <div className={styles.canvasControls}>
              <Space>
                <Button 
                  size="small" 
                  icon={<PlusOutlined />}
                  onClick={() => {
                    const newNode: Node = {
                      id: `node_${Date.now()}`,
                      type: 'custom',
                      position: { x: Math.random() * 400, y: Math.random() * 400 },
                      data: {
                        type: 'llm',
                        name: '大模型',
                        description: '调用AI大模型',
                        inputs: [{ name: 'query', type: 'string' }],
                        outputs: [{ name: 'output', type: 'string' }],
                      },
                    }
                    setNodes((nds) => [...nds, newNode])
                  }}
                >
                  添加节点
                </Button>
                <Button 
                  size="small" 
                  icon={<SettingOutlined />}
                  onClick={fixConditionEdges}
                >
                  修复边连接
                </Button>
                <Button 
                  size="small" 
                  danger
                  icon={<DeleteOutlined />}
                  onClick={() => {
                    if (selectedNode) {
                      handleDeleteNode()
                    } else if (selectedEdge) {
                      handleDeleteEdge()
                    }
                  }}
                  disabled={!selectedNode && !selectedEdge}
                >
                  删除选中
                </Button>
                {selectedEdge && (
                  <Tag color="warning">已选中连线，按 Delete 键或点击删除按钮删除</Tag>
                )}
              </Space>
            </div>
          </ReactFlow>
        </div>

        {/* 调试面板 */}
        <Drawer
          title={
            <div className={styles.drawerTitle}>
              <PlayCircleOutlined />
              <span>工作流调试</span>
            </div>
          }
          placement="right"
          width={450}
          open={debugVisible}
          onClose={() => setDebugVisible(false)}
          closable
        >
          <Tabs
            activeKey={debugActiveTab}
            onChange={async (key) => {
 setDebugActiveTab(key as 'input' | 'output' | 'logs')
 if (key === 'logs' && currentExecutionId) {
 await loadExecutionLogs(currentExecutionId)
 }
 }}
            items={[
              {
                key: 'input',
                label: '输入',
                children: (
                  <div className={styles.debugInput}>
                    {(() => {
                      const startNode = nodes.find(n => n.data.type === 'start')
                      // 从 config.inputFields 或 data.inputs 获取输入参数
                      const inputs = startNode?.data?.config?.inputFields || startNode?.data?.inputs || []
                      if (!startNode || inputs.length === 0) {
                        return (
                          <div style={{ color: '#999', padding: '20px 0' }}>
                            <div>开始节点没有定义输入参数</div>
                            <div style={{ marginTop: 8, fontSize: 12 }}>
                              请点击开始节点，在右侧配置面板中添加输入参数
                            </div>
                          </div>
                        )
                      }
                      return inputs.map((input: any) => (
                        <div key={input.name} className={styles.debugInputItem}>
                          <div className={styles.debugInputLabel}>
                            <span className={styles.debugInputName}>{input.name}</span>
                            {input.required && <span className={styles.required}>*</span>}
                            <span className={styles.debugInputType}>{input.type}</span>
                          </div>
                          <Input
                            placeholder={`请填写${input.name}`}
                            value={debugInput[input.name] || ''}
                            onChange={(e) => {
                              setDebugInput({
                                ...debugInput,
                                [input.name]: e.target.value
                              })
                            }}
                          />
                        </div>
                      ))
                    })()}
                    <Button
                      type="primary"
                      block
                      icon={<PlayCircleOutlined />}
                      loading={debugLoading}
                      onClick={handleStartDebug}
                      className={styles.debugRunButton}
                    >
                      开始运行
                    </Button>
                  </div>
                ),
              },
              {
                key: 'output',
                label: '输出',
                children: (
                  <div className={styles.debugOutput}>
                    {debugOutput ? (
                      <>
                        {/* 执行状态概览 */}
                        <div style={{ marginBottom: 16, padding: 12, background: debugOutput.status === 'completed' ? '#f6ffed' : debugOutput.status === 'waiting_approval' ? '#fffbe6' : '#fff1f0', borderRadius: 4 }}>
                          <div style={{ display: 'flex', alignItems: 'center', marginBottom: 8 }}>
                            {debugOutput.status === 'completed' ? (
                              <span style={{ color: '#52c41a', fontWeight: 500 }}>✓ 执行成功</span>
                            ) : debugOutput.status === 'waiting_approval' ? (
                              <span style={{ color: '#faad14', fontWeight: 500 }}>⏳ 等待审批</span>
                            ) : (
                              <span style={{ color: '#ff4d4f', fontWeight: 500 }}>✗ 执行失败</span>
                            )}
                            <span style={{ marginLeft: 'auto', fontSize: 12, color: '#999' }}>
                              耗时: {debugOutput.duration || 0}ms
                            </span>
                          </div>
                          {debugOutput.status === 'waiting_approval' && (
                            <div style={{ marginTop: 8 }}>
                              <div style={{ fontSize: 12, color: '#ad8b00', marginBottom: 8 }}>
                                工作流已暂停，请前往「人工审批」页面进行审批操作
                              </div>
                              <Button 
                                type="primary" 
                                size="small"
                                onClick={() => navigate('/human-approvals')}
                              >
                                前往审批
                              </Button>
                            </div>
                          )}
                          {debugOutput.id && (
                            <div style={{ marginTop: 8 }}>
                              <Button 
                                size="small"
                                onClick={async () => {
                                  try {
                                    const result = await workflowApi.getExecution(debugOutput.id)
                                    setDebugOutput(result)
                                    message.success('已刷新执行状态')
                                  } catch (error) {
                                    message.error('刷新失败')
                                  }
                                }}
                              >
                                刷新状态
                              </Button>
                            </div>
                          )}
                          {debugOutput.nodeStates && (
                            <div style={{ fontSize: 12, color: '#666', marginTop: 8 }}>
                              节点数: {Object.keys(debugOutput.nodeStates).length}
                            </div>
                          )}
                        </div>
                        
                        {/* 输出结果 */}
                        <div style={{ marginBottom: 8, fontWeight: 500 }}>执行结果：</div>
                        <pre className={styles.debugOutputContent}>
                          {JSON.stringify(debugOutput.outputs || debugOutput, null, 2)}
                        </pre>
                      </>
                    ) : (
                      <div className={styles.debugOutputEmpty}>
                        尚未运行工作流
                      </div>
                    )}
                  </div>
                ),
              },
              {
                key: 'logs',
                label: (
                  <span>
                    执行日志
                    {executionLogs.length > 0 && (
                      <span style={{ marginLeft: 4, fontSize: 12, color: '#999' }}>
                        ({executionLogs.length})
                      </span>
                    )}
                  </span>
                ),
                children: (
                  <div style={{ maxHeight: 500, overflow: 'auto', padding: '4px 0' }}>
                    {logsLoading ? (
                      <div style={{ textAlign: 'center', padding: 20 }}>
                        <Spin size="small" /> <span style={{ marginLeft: 8, color: '#999' }}>加载中...</span>
                      </div>
                    ) : logsError ? (
                      <Alert type="error" message={logsError} style={{ margin: 8 }} />
                    ) : executionLogs.length > 0 ? (
                      executionLogs.map((log) => {
                        const isSuccess = log.status === 'completed' || log.status === 'success'
                        const isError = log.status === 'failed' || log.status === 'error'
                        const borderColor = isError ? '#ff4d4f' : isSuccess ? '#52c41a' : '#1890ff'
                        const bgColor = isError ? '#fff1f0' : isSuccess ? '#f6ffed' : '#f0f7ff'
                        const statusLabel = isError ? '✗ 失败' : isSuccess ? '✓ 成功' : '⏳ 运行中'
                        const statusColor = isError ? '#ff4d4f' : isSuccess ? '#52c41a' : '#1890ff'
                        const hasOutputs = log.outputs && Object.keys(log.outputs).length > 0
                        const hasInputs = log.inputs && Object.keys(log.inputs).length > 0
                        const hasError = log.errorInfo && Object.keys(log.errorInfo).length > 0
                        return (
                          <Collapse
                            key={log.id}
                            size="small"
                            ghost
                            style={{ marginBottom: 6 }}
                            items={[{
                              key: log.id,
                              label: (
                                <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 12 }}>
                                  <span style={{ color: statusColor, fontWeight: 600, minWidth: 48 }}>{statusLabel}</span>
                                  <span style={{ fontWeight: 500, color: '#333' }}>{log.nodeName || log.nodeId}</span>
                                  <Tag style={{ fontSize: 11, padding: '0 4px', margin: 0 }}>{log.nodeType}</Tag>
                                  {log.durationMs != null && (
                                    <span style={{ color: '#999', marginLeft: 'auto', fontSize: 11 }}>{log.durationMs}ms</span>
                                  )}
                                </div>
                              ),
                              style: {
                                border: `1px solid ${borderColor}`,
                                borderRadius: 6,
                                backgroundColor: bgColor,
                                overflow: 'hidden',
                              },
                              children: (
                                <div style={{ fontSize: 12, padding: '4px 0' }}>
                                  {hasInputs && (
                                    <div style={{ marginBottom: 8 }}>
                                      <div style={{ color: '#666', fontWeight: 500, marginBottom: 4 }}>输入</div>
                                      <pre style={{
                                        background: '#f5f5f5',
                                        borderRadius: 4,
                                        padding: '6px 8px',
                                        margin: 0,
                                        fontSize: 11,
                                        overflowX: 'auto',
                                        whiteSpace: 'pre-wrap',
                                        wordBreak: 'break-all',
                                      }}>
                                        {JSON.stringify(log.inputs, null, 2)}
                                      </pre>
                                    </div>
                                  )}
                                  {hasOutputs && (
                                    <div style={{ marginBottom: 8 }}>
                                      <div style={{ color: '#666', fontWeight: 500, marginBottom: 4 }}>输出</div>
                                      <pre style={{
                                        background: '#f5f5f5',
                                        borderRadius: 4,
                                        padding: '6px 8px',
                                        margin: 0,
                                        fontSize: 11,
                                        overflowX: 'auto',
                                        whiteSpace: 'pre-wrap',
                                        wordBreak: 'break-all',
                                      }}>
                                        {JSON.stringify(log.outputs, null, 2)}
                                      </pre>
                                    </div>
                                  )}
                                  {hasError && (
                                    <div>
                                      <div style={{ color: '#ff4d4f', fontWeight: 500, marginBottom: 4 }}>错误信息</div>
                                      <pre style={{
                                        background: '#fff1f0',
                                        borderRadius: 4,
                                        padding: '6px 8px',
                                        margin: 0,
                                        fontSize: 11,
                                        overflowX: 'auto',
                                        whiteSpace: 'pre-wrap',
                                        wordBreak: 'break-all',
                                        color: '#ff4d4f',
                                      }}>
                                        {JSON.stringify(log.errorInfo, null, 2)}
                                      </pre>
                                    </div>
                                  )}
                                  {!hasInputs && !hasOutputs && !hasError && (
                                    <span style={{ color: '#999' }}>无详细数据</span>
                                  )}
                                </div>
                              ),
                            }]}
                          />
                        )
                      })
                    ) : (
                      <div style={{ textAlign: 'center', color: '#999', padding: 20 }}>
                        暂无执行日志
                      </div>
                    )}
                  </div>
                ),
              },
            ]}
          />
        </Drawer>

        {/* 右侧属性面板 */}
        <Drawer
          title={
            <div className={styles.drawerTitle}>
              <SettingOutlined />
              <span>节点配置</span>
            </div>
          }
          placement="right"
          width={400}
          open={isConfigOpen}
          onClose={() => setIsConfigOpen(false)}
          footer={
            <div className={styles.drawerFooter}>
              <Space>
                <Button onClick={() => setIsConfigOpen(false)}>取消</Button>
                <Button 
                  danger 
                  icon={<DeleteOutlined />}
                  onClick={handleDeleteNode}
                >
                  删除节点
                </Button>
                <Button 
                  type="primary" 
                  onClick={() => nodeForm.submit()}
                >
                  保存配置
                </Button>
              </Space>
            </div>
          }
        >
          <Form
            form={nodeForm}
            layout="vertical"
            onFinish={handleSaveNodeConfig}
          >
            <Form.Item
              label="节点名称"
              name="name"
              rules={[{ required: true, message: '请输入节点名称' }]}
            >
              <Input placeholder="请输入节点名称" />
            </Form.Item>
            
            <Form.Item
              label="节点描述"
              name="description"
            >
              <TextArea rows={3} placeholder="请输入节点描述" />
            </Form.Item>

            {/* 开始节点配置 */}
            {selectedNode?.data.type === 'start' && (
              <>
                <Divider>输入参数配置</Divider>
                <Form.List name="inputFields" initialValue={[{ name: 'query', type: 'string', required: true, description: '用户输入的查询内容' }]}>
                  {(fields, { add, remove }) => (
                    <>
                      {fields.map(({ key, name, ...restField }) => (
                        <div key={key} style={{ marginBottom: 16, padding: 12, border: '1px solid #f0f0f0', borderRadius: 4 }}>
                          <div style={{ display: 'flex', gap: 8, marginBottom: 8 }}>
                            <Form.Item
                              {...restField}
                              name={[name, 'name']}
                              rules={[{ required: true, message: '请输入参数名' }]}
                              style={{ flex: 1, marginBottom: 0 }}
                            >
                              <Input placeholder="参数名" />
                            </Form.Item>
                            <Form.Item
                              {...restField}
                              name={[name, 'type']}
                              initialValue="string"
                              style={{ width: 100, marginBottom: 0 }}
                            >
                              <Select>
                                <Option value="string">字符串</Option>
                                <Option value="number">数字</Option>
                                <Option value="boolean">布尔</Option>
                                <Option value="array">数组</Option>
                                <Option value="object">对象</Option>
                              </Select>
                            </Form.Item>
                            <Form.Item
                              {...restField}
                              name={[name, 'required']}
                              valuePropName="checked"
                              initialValue={true}
                              style={{ marginBottom: 0 }}
                            >
                              <Checkbox>必填</Checkbox>
                            </Form.Item>
                            <Button 
                              type="text" 
                              danger 
                              icon={<DeleteOutlined />}
                              onClick={() => remove(name)}
                            />
                          </div>
                          <Form.Item
                            {...restField}
                            name={[name, 'description']}
                            style={{ marginBottom: 0 }}
                          >
                            <Input placeholder="参数描述（可选）" />
                          </Form.Item>
                        </div>
                      ))}
                      <Button type="dashed" onClick={() => add()} block icon={<PlusOutlined />}>
                        添加输入参数
                      </Button>
                    </>
                  )}
                </Form.List>
              </>
            )}

            {/* 结束节点配置 */}
            {selectedNode?.data.type === 'end' && (
              <>
                <Divider>输出配置</Divider>
                <div style={{ color: '#666', marginBottom: 16 }}>
                  结束节点将输出前一个节点的执行结果。如果需要自定义输出字段，可以在节点描述中说明。
                </div>
              </>
            )}

            {selectedNode?.data.type === 'llm' && (
              <>
                <Divider>大模型配置</Divider>
                
                {/* Prompt 模板选择 */}
                <Form.Item label="Prompt 模板" name="promptTemplateId">
                  <Select 
                    placeholder="选择 Prompt 模板（可选）"
                    allowClear
                    showSearch
                    optionFilterProp="children"
                    loading={loadingPromptTemplates}
                    onFocus={() => {
                      if (promptTemplates.length === 0) {
                        loadPromptTemplates()
                      }
                    }}
                  >
                    {promptTemplates.length > 0 ? (
                      promptTemplates.map((template: any) => (
                        <Option key={template.id} value={template.id}>
                          {template.name} ({template.promptKey})
                        </Option>
                      ))
                    ) : (
                      <Option value="" disabled>
                        {loadingPromptTemplates ? '加载中...' : '暂无模板，请先创建'}
                      </Option>
                    )}
                  </Select>
                </Form.Item>
                
                <Form.Item label="模板版本" name="promptVersion">
                  <Input placeholder="留空使用默认版本" />
                </Form.Item>
                
                <Form.Item 
                  label="模板变量 (JSON)" 
                  name="promptVariables"
                  tooltip='使用JSON格式传入模板变量，例如：{"name": "张三", "age": 25}'
                >
                  <TextArea rows={3} placeholder='{"key": "value"}' />
                </Form.Item>
                
                <Divider>或直接输入提示词</Divider>
                
                <Form.Item label="模型选择" name="model">
                  <Select placeholder="请选择模型">
                    <Option value="qwen-max">Qwen-Max</Option>
                    <Option value="qwen-turbo">Qwen-Turbo</Option>
                    <Option value="gpt-4">GPT-4</Option>
                    <Option value="gpt-3.5-turbo">GPT-3.5-Turbo</Option>
                  </Select>
                </Form.Item>
                <Form.Item label="温度" name="temperature">
                  <Slider min={0} max={1} step={0.1} />
                </Form.Item>
                <Form.Item label="最大Token数" name="maxTokens">
                  <InputNumber min={1} max={4096} />
                </Form.Item>
                <Form.Item
                  label="系统提示词"
                  name="prompt"
                  tooltip="系统提示词用于设定AI的角色和行为准则。可点击「插入变量」将上游节点的输出注入到提示词中"
                >
                  <div>
                    {/* 变量选择器 */}
                    {(() => {
                      const upstreamVars: { label: string; value: string }[] = []
                      nodes.forEach(n => {
                        if (n.id === selectedNode?.id) return
                        const outputs: any[] = n.data?.outputs || []
                        outputs.forEach((o: any) => {
                          upstreamVars.push({
                            label: `${n.data?.name || n.id} → ${o.name}`,
                            value: `{{${n.id}.${o.name}}}`,
                          })
                        })
                      })
                      if (upstreamVars.length === 0) return null
                      return (
                        <div style={{ marginBottom: 6, display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
                          <span style={{ fontSize: 12, color: '#666' }}>插入变量：</span>
                          {upstreamVars.map(v => (
                            <Tag
                              key={v.value}
                              style={{ cursor: 'pointer', fontSize: 11 }}
                              color="blue"
                              onClick={() => {
                                const current = nodeForm.getFieldValue('prompt') || ''
                                nodeForm.setFieldValue('prompt', current + v.value)
                              }}
                            >
                              {v.label}
                            </Tag>
                          ))}
                        </div>
                      )
                    })()}
                    <Form.Item name="prompt" noStyle>
                      <TextArea rows={6} placeholder="请输入系统提示词，例如：你是一个专业的工艺知识助手，请根据参考资料回答问题。&#10;&#10;上游检索节点的结果会自动追加到此提示词后面，也可手动插入变量，例如：{{process_knowledge_1.context}}" />
                    </Form.Item>
                  </div>
                </Form.Item>
              </>
            )}

            {selectedNode?.data.type === 'knowledge' && (
              <>
                <Divider>知识库配置</Divider>
                <Form.Item label="选择知识库" name="knowledgeBaseId">
                  <Select 
                    placeholder="请选择知识库"
                    loading={loadingKnowledgeBases}
                    showSearch
                    optionFilterProp="label"
                    onFocus={() => {
                      if (knowledgeBases.length === 0) {
                        loadKnowledgeBases()
                      }
                    }}
                  >
                    {knowledgeBases.length > 0 ? (
                      knowledgeBases.map((kb: any) => (
                        <Option key={kb.id} value={kb.id} label={kb.name}>
                          <div>
                            <span style={{ fontWeight: 500 }}>{kb.name}</span>
                            <br />
                            <span style={{ fontSize: 12, color: '#999' }}>
                              {kb.documentCount || 0} 个文档 · {kb.description || '暂无描述'}
                            </span>
                          </div>
                        </Option>
                      ))
                    ) : (
                      <Option value="" disabled>
                        {loadingKnowledgeBases ? '加载中...' : '暂无知识库，请先创建'}
                      </Option>
                    )}
                  </Select>
                </Form.Item>
                <Form.Item 
                  label="检索方式" 
                  name="searchType"
                  tooltip="向量检索：基于语义相似度；关键词检索：基于关键词匹配；混合检索：结合两者"
                >
                  <Select placeholder="请选择检索方式">
                    <Option value="hybrid">混合检索（推荐）</Option>
                    <Option value="vector">向量检索</Option>
                    <Option value="keyword">关键词检索</Option>
                  </Select>
                </Form.Item>
                <Form.Item 
                  label="检索数量" 
                  name="topK"
                  tooltip="返回最相关的N条结果"
                >
                  <InputNumber min={1} max={20} style={{ width: '100%' }} placeholder="默认返回5条" />
                </Form.Item>
                <Form.Item 
                  label="相似度阈值" 
                  name="threshold"
                  tooltip="只返回相似度高于此阈值的结果"
                >
                  <Slider min={0} max={1} step={0.1} marks={{ 0: '0', 0.5: '0.5', 1: '1' }} />
                </Form.Item>
                <Form.Item 
                  label="检索提示词" 
                  name="retrievalPrompt"
                  tooltip="可选，用于优化检索效果的提示词"
                >
                  <TextArea rows={2} placeholder="例如：请检索与用户问题最相关的内容" />
                </Form.Item>
              </>
            )}

           
 {selectedNode?.data.type === 'process_knowledge' && (
 <>
 <Divider>工艺知识检索配置</Divider>
 <Form.Item label="工艺文档ID" name="processDocumentId" tooltip="可选，不填则检索当前工作空间全部工艺文档">
 <Input placeholder="例如：55f74a7d-c89f-48ec-b54d-e264972bf663" />
 </Form.Item>
 <Form.Item label="检索方式" name="searchType">
 <Select placeholder="请选择检索方式">
 <Option value="hybrid">混合检索（推荐）</Option>
 <Option value="vector">向量检索</Option>
 <Option value="text">全文检索</Option>
 </Select>
 </Form.Item>
 <Form.Item label="检索数量" name="topK">
 <InputNumber min={1} max={20} style={{ width: '100%' }} placeholder="默认返回5条" />
 </Form.Item>
 </>
 )}

 {selectedNode?.data.type === 'tool' && (
              <>
                <Divider>工具配置</Divider>
                <Form.Item label="工具类型" name="toolId">
                  <Select 
                    placeholder="请选择工具类型"
                    loading={loadingPlugins}
                    onFocus={() => {
                      console.log('工具类型下拉列表被点击，当前插件数量:', installedPlugins.length)
                      if (installedPlugins.length === 0) {
                        loadInstalledPlugins()
                      }
                    }}
                    onChange={(value) => {
                      // 当选择工具时，解析插件的参数定义
                      if (value) {
                        const plugin = installedPlugins.find((p: any) => p.id === value)
                        if (plugin) {
                          console.log('选中插件:', plugin)
                          setSelectedPlugin(plugin)
                          // 解析参数定义
                          parseToolParameters(plugin)
                        }
                      } else {
                        setSelectedPlugin(null)
                        setToolParameters([])
                      }
                    }}
                  >
                    {installedPlugins.length > 0 ? (
                      installedPlugins.map((plugin) => (
                        <Option key={plugin.id} value={plugin.id}>
                          {plugin.name}
                        </Option>
                      ))
                    ) : (
                      <Option value="" disabled>
                        {loadingPlugins ? '加载中...' : '暂无已安装的插件'}
                      </Option>
                    )}
                  </Select>
                </Form.Item>
                
                {/* 动态参数表单 */}
                {toolParameters.length > 0 && (
                  <>
                    <Divider>参数配置</Divider>
                    <div style={{ marginBottom: 12, padding: '8px 12px', background: '#f6f8fa', borderRadius: 4 }}>
                      <div style={{ fontSize: 13, color: '#666', marginBottom: 4 }}>
                        <Tag color="blue" style={{ marginRight: 4 }}>必填</Tag>
                        参数为必填项，请输入值或选择变量引用
                      </div>
                      <div style={{ fontSize: 12, color: '#999' }}>
                        变量格式: <code style={{ background: '#fff', padding: '2px 6px', borderRadius: 3 }}>{"{{节点ID.输出字段}}"}</code>
                      </div>
                    </div>
                    
                    {toolParameters.filter(p => p.required).map((param, index) => (
                      <Form.Item
                        key={param.name}
                        label={param.name}
                        name={['toolParamsMap', param.name]}
                        rules={[{ required: true, message: `请输入 ${param.name}` }]}
                        help={param.description}
                        tooltip={param.description}
                      >
                        <ToolParamInput nodes={nodes} param={param} />
                      </Form.Item>
                    ))}
                    
                    {toolParameters.some(p => !p.required) && (
                      <>
                        <div style={{ marginTop: 16, marginBottom: 8 }}>
                          <Tag color="default">可选参数</Tag>
                        </div>
                        {toolParameters.filter(p => !p.required).map((param, index) => (
                          <Form.Item
                            key={param.name}
                            label={param.name}
                            name={['toolParamsMap', param.name]}
                            help={param.description}
                            tooltip={param.description}
                          >
                            <ToolParamInput nodes={nodes} param={param} />
                          </Form.Item>
                        ))}
                      </>
                    )}
                  </>
                )}
                
                {/* 如果没有解析到参数，显示JSON输入框 */}
                {toolParameters.length === 0 && selectedPlugin && (
                  <>
                    <Divider>参数配置</Divider>
                    <Form.Item 
                      label="工具参数(JSON)" 
                      name="toolParams"
                      help="无法解析参数定义，请手动输入JSON格式参数"
                      rules={[
                        {
                          validator: (_, value) => {
                            if (!value || value.trim() === '') return Promise.resolve()
                            try {
                              JSON.parse(value)
                              return Promise.resolve()
                            } catch (e) {
                              return Promise.reject(new Error('请输入有效的JSON格式'))
                            }
                          }
                        }
                      ]}
                    >
                      <Input.TextArea 
                        rows={4}
                        placeholder='{"key": "your_api_key", "ip": "114.247.50.2"}'
                        style={{ fontFamily: 'monospace' }}
                      />
                    </Form.Item>
                  </>
                )}
                
                {/* 变量说明 */}
                {selectedPlugin && (
                  <div style={{ fontSize: 12, color: '#666', lineHeight: 1.6, marginTop: 16, padding: 8, background: '#f5f5f5', borderRadius: 4 }}>
                    <p style={{ marginBottom: 4 }}><strong>变量引用说明：</strong></p>
                    <p style={{ marginBottom: 4 }}>• 选择"变量引用"后，从下拉列表中选择节点输出</p>
                    <p style={{ marginBottom: 4 }}>• 格式: {"{{节点ID.输出字段名}}"}</p>
                    <p style={{ marginBottom: 0 }}>• 例如: {"{{start_xxx.query}}"} 表示开始节点的query输出</p>
                  </div>
                )}
              </>
            )}

            {selectedNode?.data.type === 'condition' && (
              <>
                <Divider>分支配置</Divider>
                <Form.List name="branches">
                  {(fields, { add, remove }) => (
                    <>
                      {fields.map(({ key, name, ...restField }) => (
                        <Card
                          key={key}
                          size="small"
                          style={{ marginBottom: 16 }}
                          extra={
                            <Button
                              type="text"
                              danger
                              icon={<DeleteOutlined />}
                              onClick={() => remove(name)}
                            />
                          }
                        >
                          <Form.Item
                            {...restField}
                            name={[name, 'id']}
                            initialValue={`branch_${selectedNode.id}_${name}`}
                            hidden
                          >
                            <Input />
                          </Form.Item>
                          <Form.Item
                            {...restField}
                            label="分支名称"
                            name={[name, 'name']}
                            rules={[{ required: true, message: '请输入分支名称' }]}
                          >
                            <Input placeholder="请输入分支名称" />
                          </Form.Item>
                          <Form.Item
                            {...restField}
                            label="条件表达式"
                            name={[name, 'condition']}
                            tooltip="使用 {{变量名}} 引用变量，支持 >, <, >=, <=, ==, !=, contains 操作符"
                            rules={[{ required: true, message: '请输入条件表达式' }]}
                          >
                            <TextArea rows={2} placeholder='例如: {{score}} >= 60 或 {{type}} == "vip"' />
                          </Form.Item>
                          <Form.Item
                            {...restField}
                            name={[name, 'default']}
                            valuePropName="checked"
                          >
                            <Checkbox>设为默认分支</Checkbox>
                          </Form.Item>
                        </Card>
                      ))}
                      <Button
                        type="dashed"
                        onClick={() => add({
                          id: `branch_${Date.now()}_${fields.length}`,
                          name: `分支${fields.length + 1}`,
                          condition: '',
                          default: fields.length === 0,
                        })}
                        block
                        icon={<PlusOutlined />}
                      >
                        添加分支
                      </Button>
                    </>
                  )}
                </Form.List>
              </>
            )}

            {selectedNode?.data.type === 'error' && (
              <>
                <Divider>错误处理配置</Divider>
                <div style={{ marginBottom: 12, padding: 12, background: '#fff1f0', borderRadius: 4, border: '1px solid #ffa39e' }}>
                  <div style={{ fontSize: 13, color: '#cf1322', marginBottom: 4 }}>
                    <WarningOutlined style={{ marginRight: 4 }} />
                    错误处理节点说明
                  </div>
                  <div style={{ fontSize: 12, color: '#666' }}>
                    当连接到此节点的上游节点执行失败时，错误处理节点会被触发。您可以将错误处理节点连接到任何可能失败的节点。
                  </div>
                </div>
                <Form.Item 
                  label="处理方式" 
                  name="handleType"
                  tooltip="选择错误发生时的处理方式"
                >
                  <Select placeholder="请选择处理方式">
                    <Option value="log">记录日志</Option>
                    <Option value="default">返回默认值</Option>
                    <Option value="retry">重试原节点</Option>
                    <Option value="notify">发送通知</Option>
                    <Option value="custom">自定义处理</Option>
                  </Select>
                </Form.Item>
                <Form.Item 
                  label="默认值" 
                  name="defaultValue"
                  tooltip="当选择'返回默认值'时，此值将作为输出返回"
                >
                  <Input placeholder="请输入默认返回值" />
                </Form.Item>
                <Form.Item 
                  label="自定义消息" 
                  name="customMessage"
                  tooltip="自定义错误处理消息或通知内容"
                >
                  <TextArea rows={3} placeholder="请输入自定义消息内容" />
                </Form.Item>
                <div style={{ fontSize: 12, color: '#666', marginTop: 8, padding: 8, background: '#f5f5f5', borderRadius: 4 }}>
                  <p style={{ marginBottom: 4 }}><strong>输出变量：</strong></p>
                  <p style={{ marginBottom: 4 }}>• <code>errorMessage</code> - 错误信息</p>
                  <p style={{ marginBottom: 4 }}>• <code>errorNode</code> - 发生错误的节点ID</p>
                  <p style={{ marginBottom: 4 }}>• <code>errorType</code> - 错误类型</p>
                  <p style={{ marginBottom: 0 }}>• <code>result</code> - 处理结果</p>
                </div>
              </>
            )}

            {selectedNode?.data.type === 'loop' && (
              <>
                <Divider>循环配置</Divider>
                <div style={{ marginBottom: 12, padding: 12, background: '#f9f0ff', borderRadius: 4, border: '1px solid #d3adf7' }}>
                  <div style={{ fontSize: 13, color: '#722ed1', marginBottom: 4 }}>
                    <SyncOutlined style={{ marginRight: 4 }} />
                    循环节点说明
                  </div>
                  <div style={{ fontSize: 12, color: '#666' }}>
                    循环节点会重复执行连接到它的"循环体"输出端口的节点。您可以将需要重复执行的节点连接到循环体端口。
                  </div>
                </div>
                <Form.Item 
                  label="循环类型" 
                  name="loopType"
                  tooltip="选择循环的执行方式"
                >
                  <Select placeholder="请选择循环类型">
                    <Option value="count">固定次数</Option>
                    <Option value="condition">条件循环</Option>
                    <Option value="forEach">遍历数组</Option>
                  </Select>
                </Form.Item>
                <Form.Item 
                  label="循环次数" 
                  name="count"
                  tooltip="固定循环模式下执行的次数"
                >
                  <InputNumber min={1} max={100} style={{ width: '100%' }} placeholder="请输入循环次数" />
                </Form.Item>
                <Form.Item 
                  label="循环条件" 
                  name="condition"
                  tooltip="条件循环模式下，每次迭代前评估此条件，为true时继续循环"
                >
                  <Input placeholder="例如: loopIndex < 10" />
                </Form.Item>
                <Form.Item 
                  label="遍历变量" 
                  name="arrayVariable"
                  tooltip="遍历循环模式下，要遍历的数组变量名"
                >
                  <Input placeholder="例如: items 或 {{llm_xxx.results}}" />
                </Form.Item>
                <div style={{ fontSize: 12, color: '#666', marginTop: 8, padding: 8, background: '#f5f5f5', borderRadius: 4 }}>
                  <p style={{ marginBottom: 4 }}><strong>循环变量：</strong></p>
                  <p style={{ marginBottom: 4 }}>• <code>loopIndex</code> - 当前迭代索引（从0开始）</p>
                  <p style={{ marginBottom: 4 }}>• <code>loopCount</code> - 总循环次数</p>
                  <p style={{ marginBottom: 4 }}>• <code>loopFirst</code> - 是否是第一次迭代</p>
                  <p style={{ marginBottom: 4 }}>• <code>loopLast</code> - 是否是最后一次迭代</p>
                  <p style={{ marginBottom: 0 }}>• <code>loopItem</code> - 当前遍历项（仅遍历模式）</p>
                </div>
              </>
            )}

            {selectedNode?.data.type === 'http' && (
              <>
                <Divider>HTTP请求配置</Divider>
                <div style={{ marginBottom: 12, padding: 12, background: '#e6f7ff', borderRadius: 4, border: '1px solid #91d5ff' }}>
                  <div style={{ fontSize: 13, color: '#1890ff', marginBottom: 4 }}>
                    <GlobalOutlined style={{ marginRight: 4 }} />
                    HTTP请求节点说明
                  </div>
                  <div style={{ fontSize: 12, color: '#666' }}>
                    发送HTTP请求获取外部数据。支持GET、POST、PUT、DELETE等方法，可配置请求头和请求体。
                  </div>
                </div>
                <Form.Item 
                  label="请求方法" 
                  name="method"
                  rules={[{ required: true, message: '请选择请求方法' }]}
                >
                  <Select placeholder="请选择请求方法">
                    <Option value="GET">GET</Option>
                    <Option value="POST">POST</Option>
                    <Option value="PUT">PUT</Option>
                    <Option value="DELETE">DELETE</Option>
                    <Option value="PATCH">PATCH</Option>
                  </Select>
                </Form.Item>
                <Form.Item 
                  label="请求URL" 
                  name="url"
                  rules={[{ required: true, message: '请输入请求URL' }]}
                  tooltip="支持变量引用，如 https://api.example.com/{{llm_xxx.param}}"
                >
                  <Input placeholder="https://api.example.com/data" />
                </Form.Item>
                <Form.Item 
                  label="超时时间(ms)" 
                  name="timeout"
                  tooltip="请求超时时间，单位毫秒"
                >
                  <InputNumber min={1000} max={300000} style={{ width: '100%' }} placeholder="默认30000ms" />
                </Form.Item>
                <Form.Item 
                  label="请求头" 
                  name="headers"
                  tooltip="JSON格式的请求头，如 {&quot;Authorization&quot;: &quot;Bearer xxx&quot;}"
                >
                  <TextArea 
                    rows={3} 
                    placeholder='{"Content-Type": "application/json", "Authorization": "Bearer {{start_xxx.token}}"}'
                    style={{ fontFamily: 'monospace' }}
                  />
                </Form.Item>
                <Form.Item 
                  label="请求体" 
                  name="body"
                  tooltip="POST/PUT请求的请求体，支持JSON格式和变量引用"
                >
                  <TextArea 
                    rows={5} 
                    placeholder='{"query": "{{start_xxx.query}}", "limit": 10}'
                    style={{ fontFamily: 'monospace' }}
                  />
                </Form.Item>
                <div style={{ fontSize: 12, color: '#666', marginTop: 8, padding: 8, background: '#f5f5f5', borderRadius: 4 }}>
                  <p style={{ marginBottom: 4 }}><strong>输出变量：</strong></p>
                  <p style={{ marginBottom: 4 }}>• <code>statusCode</code> - HTTP状态码</p>
                  <p style={{ marginBottom: 4 }}>• <code>body</code> - 响应体内容</p>
                  <p style={{ marginBottom: 4 }}>• <code>data</code> - 解析后的JSON数据</p>
                  <p style={{ marginBottom: 0 }}>• <code>headers</code> - 响应头</p>
                </div>
              </>
            )}

            {selectedNode?.data.type === 'code' && (
              <>
                <Divider>代码执行配置</Divider>
                <div style={{ marginBottom: 12, padding: 12, background: '#f9f0ff', borderRadius: 4, border: '1px solid #d3adf7' }}>
                  <div style={{ fontSize: 13, color: '#722ed1', marginBottom: 4 }}>
                    <PlayCircleOutlined style={{ marginRight: 4 }} />
                    代码执行节点说明
                  </div>
                  <div style={{ fontSize: 12, color: '#666' }}>
                    执行自定义代码进行数据处理、转换或计算。支持 JavaScript 和 Python 两种语言。
                  </div>
                </div>
                <Form.Item 
                  label="编程语言" 
                  name="language"
                  rules={[{ required: true, message: '请选择编程语言' }]}
                >
                  <Select placeholder="请选择编程语言">
                    <Option value="javascript">JavaScript</Option>
                    <Option value="python">Python</Option>
                  </Select>
                </Form.Item>
                <Form.Item 
                  label="代码" 
                  name="code"
                  rules={[{ required: true, message: '请输入代码' }]}
                  tooltip="代码可以访问输入变量，必须返回结果"
                >
                  <TextArea 
                    rows={12} 
                    placeholder={`// JavaScript 示例\n// 输入变量可通过 inputs 对象访问\nconst result = inputs.query.toUpperCase();\nreturn { result };`}
                    style={{ fontFamily: 'monospace', fontSize: 12 }}
                  />
                </Form.Item>
                <Form.Item 
                  label="超时时间(ms)" 
                  name="timeout"
                  tooltip="代码执行超时时间，单位毫秒"
                >
                  <InputNumber min={1000} max={60000} style={{ width: '100%' }} placeholder="默认5000ms" />
                </Form.Item>
                <div style={{ fontSize: 12, color: '#666', marginTop: 8, padding: 8, background: '#f5f5f5', borderRadius: 4 }}>
                  <p style={{ marginBottom: 4 }}><strong>使用说明：</strong></p>
                  <p style={{ marginBottom: 4 }}>• 通过 <code>inputs</code> 对象访问上游节点的输出</p>
                  <p style={{ marginBottom: 4 }}>• 使用 <code>return</code> 返回结果对象</p>
                  <p style={{ marginBottom: 0 }}>• 返回的对象中的字段将作为输出变量</p>
                </div>
              </>
            )}

            {selectedNode?.data.type === 'query_rewrite' && (
              <>
                <Divider>查询改写配置</Divider>
                <div style={{ marginBottom: 12, padding: 12, background: '#fff7e6', borderRadius: 4, border: '1px solid #ffd591' }}>
                  <div style={{ fontSize: 13, color: '#fa8c16', marginBottom: 4 }}>
                    <ThunderboltOutlined style={{ marginRight: 4 }} />
                    查询改写节点说明
                  </div>
                  <div style={{ fontSize: 12, color: '#666' }}>
                    改写用户查询以提高检索效果。支持扩展、简化、多查询等多种改写模式。
                  </div>
                </div>
                <Form.Item 
                  label="改写模式" 
                  name="rewriteMode"
                  rules={[{ required: true, message: '请选择改写模式' }]}
                  tooltip="选择查询改写的策略"
                >
                  <Select placeholder="请选择改写模式">
                    <Option value="expand">扩展查询 - 添加同义词和相关词</Option>
                    <Option value="simplify">简化查询 - 提取核心关键词</Option>
                    <Option value="multi">多查询生成 - 生成多个相关查询</Option>
                    <Option value="hyde">HyDE - 假设文档嵌入</Option>
                  </Select>
                </Form.Item>
                <Form.Item 
                  label="输入变量" 
                  name="inputVariable"
                  rules={[{ required: true, message: '请输入变量引用' }]}
                  tooltip="要改写的查询文本，使用 {{节点ID.字段名}} 引用"
                >
                  <Input placeholder="{{start.query}}" />
                </Form.Item>
                <Form.Item 
                  label="改写数量" 
                  name="rewriteCount"
                  tooltip="多查询模式下生成的查询数量"
                >
                  <InputNumber min={1} max={5} style={{ width: '100%' }} placeholder="默认3" />
                </Form.Item>
                <Form.Item 
                  label="模型" 
                  name="model"
                  tooltip="用于查询改写的AI模型"
                >
                  <Select placeholder="请选择模型">
                    <Option value="qwen-turbo">通义千问 Turbo</Option>
                    <Option value="qwen-plus">通义千问 Plus</Option>
                    <Option value="qwen-max">通义千问 Max</Option>
                  </Select>
                </Form.Item>
                <div style={{ fontSize: 12, color: '#666', marginTop: 8, padding: 8, background: '#f5f5f5', borderRadius: 4 }}>
                  <p style={{ marginBottom: 4 }}><strong>输出变量：</strong></p>
                  <p style={{ marginBottom: 4 }}>• <code>rewrittenQuery</code> - 改写后的查询</p>
                  <p style={{ marginBottom: 4 }}>• <code>queries</code> - 多查询模式下的查询列表</p>
                  <p style={{ marginBottom: 0 }}>• <code>originalQuery</code> - 原始查询</p>
                </div>
              </>
            )}

            {selectedNode?.data.type === 'variable_aggregate' && (
              <>
                <Divider>变量聚合配置</Divider>
                <div style={{ marginBottom: 12, padding: 12, background: '#e6fffb', borderRadius: 4, border: '1px solid #87e8de' }}>
                  <div style={{ fontSize: 13, color: '#13c2c2', marginBottom: 4 }}>
                    <DownOutlined style={{ marginRight: 4 }} />
                    变量聚合节点说明
                  </div>
                  <div style={{ fontSize: 12, color: '#666' }}>
                    将多个上游节点的变量聚合为一个输出。支持合并、列表、连接等多种聚合方式。
                  </div>
                </div>
                <Form.Item 
                  label="聚合模式" 
                  name="aggregateMode"
                  rules={[{ required: true, message: '请选择聚合模式' }]}
                  tooltip="选择变量聚合的方式"
                >
                  <Select placeholder="请选择聚合模式">
                    <Option value="merge">合并 - 将多个对象合并为一个</Option>
                    <Option value="list">列表 - 将多个值组成列表</Option>
                    <Option value="concat">连接 - 将多个字符串连接</Option>
                    <Option value="first">取第一个 - 返回第一个非空值</Option>
                    <Option value="template">模板 - 使用模板组合变量</Option>
                  </Select>
                </Form.Item>
                <Form.Item 
                  label="输入变量" 
                  name="inputVariables"
                  rules={[{ required: true, message: '请输入变量引用' }]}
                  tooltip="要聚合的变量列表，每行一个变量引用"
                >
                  <TextArea 
                    rows={4} 
                    placeholder={"{{llm_1.output}}\n{{knowledge_1.result}}\n{{http_1.data}}"}
                    style={{ fontFamily: 'monospace' }}
                  />
                </Form.Item>
                <Form.Item 
                  label="输出名称" 
                  name="outputName"
                  tooltip="聚合后输出的变量名称"
                >
                  <Input placeholder="result" />
                </Form.Item>
                <Form.Item 
                  label="分隔符" 
                  name="separator"
                  tooltip="连接模式下的分隔符"
                >
                  <Input placeholder="默认为换行符" />
                </Form.Item>
                <div style={{ fontSize: 12, color: '#666', marginTop: 8, padding: 8, background: '#f5f5f5', borderRadius: 4 }}>
                  <p style={{ marginBottom: 4 }}><strong>输出变量：</strong></p>
                  <p style={{ marginBottom: 0 }}>• <code>result</code> - 聚合后的结果（名称可自定义）</p>
                </div>
              </>
            )}

            {/* 人工审批节点配置 */}
            {selectedNode?.data.type === 'humanApproval' && (
              <>
                <Divider>人工审批配置</Divider>
                
                {/* 提交方式 */}
                <Form.Item label="提交方式" tooltip="选择审批请求的发送渠道">
                  <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
                    {[
                      { value: 'webapp', label: 'Web应用', icon: '🌐', desc: '在Web应用中显示' },
                      { value: 'email', label: '邮件', icon: '📧', desc: '通过邮件发送' },
                    ].map((item) => {
                      const isSelected = selectedSubmitMethods.includes(item.value)
                      return (
                        <div
                          key={item.value}
                          onClick={() => {
                            const newMethods = isSelected
                              ? selectedSubmitMethods.filter((m) => m !== item.value)
                              : [...selectedSubmitMethods, item.value]
                            setSelectedSubmitMethods(newMethods)
                            nodeForm.setFieldValue('submitMethods', newMethods)
                          }}
                          style={{
                            width: 110,
                            padding: 16,
                            border: `2px solid ${isSelected ? '#1890ff' : '#e8e8e8'}`,
                            borderRadius: 12,
                            textAlign: 'center',
                            cursor: 'pointer',
                            background: isSelected ? '#e6f7ff' : '#fafafa',
                            transition: 'all 0.2s ease',
                            transform: isSelected ? 'scale(1.02)' : 'scale(1)',
                          }}
                        >
                          <div style={{ fontSize: 28, marginBottom: 8 }}>{item.icon}</div>
                          <div style={{ fontSize: 13, fontWeight: 500, color: isSelected ? '#1890ff' : '#333' }}>
                            {item.label}
                          </div>
                          <div style={{ fontSize: 11, color: '#999', marginTop: 4 }}>{item.desc}</div>
                        </div>
                      )
                    })}
                  </div>
                  <Form.Item name="submitMethods" noStyle initialValue={['webapp']}>
                    <Input type="hidden" />
                  </Form.Item>
                </Form.Item>

                {/* 审批标题 */}
                <Form.Item 
                  label="审批标题" 
                  name="approvalTitle"
                  rules={[{ required: true, message: '请输入审批标题' }]}
                  tooltip="显示给审批人的标题"
                >
                  <Input placeholder="请输入审批标题，如：请确认此操作" />
                </Form.Item>

                {/* 审批描述 */}
                <Form.Item 
                  label="审批描述" 
                  name="approvalDescription"
                  tooltip="详细说明审批内容"
                >
                  <TextArea rows={3} placeholder="请输入审批描述，说明需要审批的事项..." />
                </Form.Item>

                {/* 审批类型 */}
                <Form.Item 
                  label="审批类型" 
                  name="approvalType"
                  rules={[{ required: true, message: '请选择审批类型' }]}
                  tooltip="选择审批的操作方式"
                >
                  <Select placeholder="请选择审批类型">
                    <Option value="approval">审批确认 - 通过/拒绝</Option>
                    <Option value="form">表单填写 - 用户填写数据</Option>
                    <Option value="choice">选择分支 - 用户选择路径</Option>
                  </Select>
                </Form.Item>

                {/* 表单内容 - 仅表单类型显示 */}
                {nodeForm.getFieldValue('approvalType') === 'form' && (
                  <Form.Item 
                    label="表单字段定义" 
                    name="formFields"
                    tooltip="定义用户需要填写的表单字段，JSON格式"
                  >
                    <TextArea 
                      rows={6} 
                      placeholder={`[
  {"name": "comment", "label": "审批意见", "type": "text", "required": true},
  {"name": "score", "label": "评分", "type": "number", "required": false}
]`}
                      style={{ fontFamily: 'monospace', fontSize: 12 }}
                    />
                  </Form.Item>
                )}

                {/* 用户操作按钮 */}
                <Form.Item label="用户操作" tooltip="定义用户可执行的操作按钮">
                  <Form.List name="userActions" initialValue={[{ id: 'approve', label: '通过' }, { id: 'reject', label: '拒绝' }]}>
                    {(fields, { add, remove }) => (
                      <>
                        {fields.map(({ key, name, ...restField }) => (
                          <div key={key} style={{ display: 'flex', gap: 8, marginBottom: 8 }}>
                            <Form.Item
                              {...restField}
                              name={[name, 'id']}
                              style={{ flex: 1, marginBottom: 0 }}
                            >
                              <Input placeholder="操作ID，如 approve" />
                            </Form.Item>
                            <Form.Item
                              {...restField}
                              name={[name, 'label']}
                              style={{ flex: 1, marginBottom: 0 }}
                            >
                              <Input placeholder="按钮文本，如 通过" />
                            </Form.Item>
                            <Button 
                              type="text" 
                              danger 
                              icon={<DeleteOutlined />}
                              onClick={() => remove(name)}
                            />
                          </div>
                        ))}
                        <Button 
                          type="dashed" 
                          onClick={() => add({ id: '', label: '' })} 
                          block 
                          icon={<PlusOutlined />}
                        >
                          添加操作按钮
                        </Button>
                      </>
                    )}
                  </Form.List>
                </Form.Item>

                {/* 超时设置 */}
                <Form.Item label="超时设置" tooltip="审批等待的最长时间">
                  <div style={{ display: 'flex', gap: 8 }}>
                    <Form.Item name="timeoutValue" noStyle initialValue={3}>
                      <InputNumber min={1} max={999} style={{ width: 100 }} />
                    </Form.Item>
                    <Form.Item name="timeoutUnit" noStyle initialValue="小时">
                      <Select style={{ width: 80 }}>
                        <Option value="分钟">分钟</Option>
                        <Option value="小时">小时</Option>
                        <Option value="天">天</Option>
                      </Select>
                    </Form.Item>
                  </div>
                </Form.Item>

                {/* 超时处理 */}
                <Form.Item 
                  label="超时处理" 
                  name="timeoutAction"
                  tooltip="超时后的处理策略"
                >
                  <Select placeholder="请选择超时处理方式">
                    <Option value="auto_approve">自动通过</Option>
                    <Option value="auto_reject">自动拒绝</Option>
                    <Option value="notify">发送提醒通知</Option>
                    <Option value="cancel">取消工作流</Option>
                  </Select>
                </Form.Item>

                {/* 审批人配置 */}
                <Form.Item 
                  label="审批人" 
                  name="approverType"
                  tooltip="指定审批人"
                >
                  <Select placeholder="请选择审批人类型">
                    <Option value="initiator">流程发起人</Option>
                    <Option value="specific">指定用户</Option>
                    <Option value="role">指定角色</Option>
                    <Option value="any">任意人</Option>
                  </Select>
                </Form.Item>

                {nodeForm.getFieldValue('approverType') === 'specific' && (
                  <Form.Item 
                    label="指定审批人ID" 
                    name="approverIds"
                    tooltip="输入审批人ID，多个用逗号分隔"
                  >
                    <Input placeholder="user1,user2,user3" />
                  </Form.Item>
                )}

                {/* 输出变量说明 */}
                <div style={{ fontSize: 12, color: '#666', marginTop: 16, padding: 12, background: '#f5f5f5', borderRadius: 4 }}>
                  <p style={{ marginBottom: 4 }}><strong>输出变量：</strong></p>
                  <p style={{ marginBottom: 4 }}>• <code>approvalResult</code> - 审批结果 (approved/rejected)</p>
                  <p style={{ marginBottom: 4 }}>• <code>approver</code> - 审批人信息</p>
                  <p style={{ marginBottom: 4 }}>• <code>approvedAt</code> - 审批时间</p>
                  <p style={{ marginBottom: 4 }}>• <code>comment</code> - 审批意见</p>
                  <p style={{ marginBottom: 0 }}>• <code>formData</code> - 表单数据（表单类型时）</p>
                </div>
              </>
            )}
          </Form>
        </Drawer>
      </div>
    </div>
  )
}

const WorkflowDesignerWithProvider = () => (
  <ReactFlowProvider>
    <WorkflowDesignerNew />
  </ReactFlowProvider>
)

export default WorkflowDesignerWithProvider