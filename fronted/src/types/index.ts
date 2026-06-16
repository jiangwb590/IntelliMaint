// 用户类型
export interface User {
  id: string
  username: string
  name?: string
  email: string
  avatarUrl?: string
  createdAt?: string
  updatedAt?: string
}

// 登录请求
export interface LoginRequest {
  username: string
  password: string
}

// 登录响应
export interface LoginResponse {
  token: string
  tokenType: string
  expiresIn: number
  user: User
  workspaceId?: string
}

// 注册请求
export interface RegisterRequest {
  username: string
  email: string
  password: string
}

// 应用类型
export interface App {
  id: string
  name: string
  description?: string
  icon?: string
  iconUrl?: string
  appType?: 'chat' | 'workflow' | 'agent'  // 应用类型：聊天、工作流、智能体
  category?: 'assistant' | 'hr' | 'writing' | 'marketing' | 'ecommerce' | 'other'  // 业务分类
  mode: 'chat' | 'workflow' | 'agent'  // 与appType保持一致，兼容前端
  status: 'draft' | 'published' | 'archived'
  isPublic?: boolean  // 是否公开，公开的应用会显示在应用广场
  workspaceId?: string  // 工作空间ID
  config?: AppConfig
  modelConfig?: ModelConfig
  metadata?: AppMetadata
  openingMessage?: string
  knowledgeBaseIds?: string[]
  pluginIds?: string[]
  workflowId?: string
  workflowIds?: string[]
  createdByName?: string
  createdAt: string
  updatedAt: string
  createdBy: string
}

export interface AppMetadata {
  systemPrompt?: string
  openingQuestions?: string[]
  longTermMemory?: boolean
  questionSuggestion?: boolean
  voiceInput?: boolean
  voiceOutput?: boolean
  contentReview?: ContentReviewConfig
}

export interface ContentReviewConfig {
  enabled: boolean
  inputReview: boolean
  outputReview: boolean
  sensitiveWords: string[]
  action: 'block' | 'replace' | 'warn'
}

export interface AppConfig {
  model?: ModelConfig
  systemPrompt?: string
  welcomeMessage?: string
  knowledgeBaseIds?: string[]
  workflowId?: string
  tools?: ToolConfig[]
  variables?: Variable[]
}

export interface ToolConfig {
  id: string
  name: string
  enabled: boolean
  config?: Record<string, any>
}

export interface Variable {
  name: string
  type: 'string' | 'number' | 'boolean' | 'select'
  label: string
  required: boolean
  defaultValue?: any
  options?: { label: string; value: any }[]
}

// API Key类型
export interface ApiKey {
  id: string
  name: string
  key: string
  status: 'active' | 'revoked'
  createdAt: string
  expiresAt?: string
  lastUsedAt?: string
}

// 工作流类型
export interface Workflow {
  id: string
  name: string
  nameEn?: string
  description?: string
  status: 'draft' | 'published' | 'archived'
  definition?: string | WorkflowDefinition  // DSL JSON 字符串或对象
  nodeCount?: number
  nodes: WorkflowNode[]
  edges: WorkflowEdge[]
  createdAt: string
  updatedAt: string
}

// 工作流定义对象
export interface WorkflowDefinition {
  nodes: WorkflowNode[]
  edges: WorkflowEdge[]
  variables?: Record<string, any>
}

export interface WorkflowNode {
  id: string
  type: 'start' | 'end' | 'llm' | 'knowledge' | 'process_knowledge' | 'tool' | 'condition' | 'agent'
  position: { x: number; y: number } | number[]
  data: {
    name?: string
    description?: string
    config?: Record<string, any>
    inputs?: Record<string, any>
    outputs?: Record<string, any>
  }
}

export interface WorkflowEdge {
  id: string
  source: string
  target: string
  sourceHandle?: string | null
  targetHandle?: string | null
  condition?: string
}

// 工作流执行
export interface WorkflowExecution {
  id: string
  workflowId: string
  status: 'pending' | 'running' | 'completed' | 'failed'
  inputs: Record<string, any>
  outputs?: Record<string, any>
  nodeExecutions: NodeExecution[]
  startedAt: string
  completedAt?: string
  error?: string
  // 扩展属性
  executionLog?: string
  durationMs?: number
  errorMessage?: string
  triggeredBy?: string
  nodeStates?: Record<string, any>
}

export interface NodeExecution {
  nodeId: string
  status: 'pending' | 'running' | 'completed' | 'failed'
  inputs?: Record<string, any>
  outputs?: Record<string, any>
  startedAt?: string
  completedAt?: string
  error?: string
}

// 知识库类型
export interface KnowledgeBase {
  id: string
  name: string
  description?: string
  icon?: string
  type: 'document' | 'qa' | 'web'
  documentCount: number
  totalTokens: number
  status: 'processing' | 'ready' | 'error'
  workspaceId?: string
  createdAt: string
  updatedAt: string
}

export interface Document {
  id: string
  knowledgeBaseId: string
  name: string
  type: string
  size: number
  status: 'pending' | 'processing' | 'completed' | 'failed'
  charCount?: number
  chunkCount?: number
  tokenCount?: number
  metadata?: Record<string, any>
  createdAt: string
  // 后端返回的字段名映射
  fileName?: string
  fileType?: string
  fileSize?: number
}

// 文档分片类型
export interface DocumentChunk {
  id: string
  documentId: string
  knowledgeBaseId: string
  content: string
  charCount: number
  tokens?: number
  keywords?: string[]
  index: number
  chunkIndex?: number
  metadata?: Record<string, any>
  createdAt: string
  updatedAt: string
  enabled?: boolean
}

// 插件工具类型
export interface PluginTool {
  id: string
  name: string
  description?: string
  enabled?: boolean
}

// 插件类型
export interface Plugin {
  id: string
  name: string
  nameEn?: string
  description: string
  version?: string
  author?: string
  icon?: string
  iconUrl?: string
  category: string
  tags?: string[]
  status: 'active' | 'inactive'
  config?: Record<string, any>
  installed?: boolean
  installCount?: number
  tools?: PluginTool[]
  provider?: string
  isBuiltin?: boolean
  isOfficial?: boolean
  workspaceId?: string
  openapiSchema?: Record<string, any>
  usageCount?: number
  createdAt?: string
  updatedAt?: string
  hasApiKey?: boolean // 是否已配置API Key
}

// API响应类型
export interface ApiResponse<T = any> {
  code: number
  message: string
  data?: T
}

// 分页请求
export interface PageRequest {
  page?: number
  size?: number
  sort?: string
  order?: 'asc' | 'desc'
}

// 分页响应
export interface PaginatedResponse<T> {
  content: T[]
  totalElements: number
  totalPages: number
  size: number
  number: number
  first: boolean
  last: boolean
  // 兼容不同的API响应格式
  list?: T[]
  page?: number
  total?: number
}

// 工作空间
export interface Workspace {
  id: string
  name: string
  description?: string
  owner: string
  members: WorkspaceMember[]
  createdAt: string
}

export interface WorkspaceMember {
  id: string
  username: string
  email: string
  role: 'owner' | 'admin' | 'member'
  joinedAt: string
}

// 聊天消息
export interface ChatMessage {
  id: string
  role: 'user' | 'assistant' | 'system'
  content: string
  timestamp: string
  metadata?: {
    model?: string
    tokens?: number
    latency?: number
    sources?: KnowledgeSource[]
  }
}

export interface KnowledgeSource {
  documentId: string
  documentName: string
  content: string
  score: number
}

// 会话
export interface Conversation {
  id: string
  appId: string
  title: string
  messages: ChatMessage[]
  isPinned: boolean
  createdAt: string
  updatedAt: string
}

// 模型配置
export interface ModelConfig {
  provider: 'dashscope' | 'openai' | 'ollama' | 'anthropic' | 'azure'
  model: string
  apiKey?: string
  temperature?: number
  maxTokens?: number
  topP?: number
  frequencyPenalty?: number
  presencePenalty?: number
}

// Prompt模板
export interface PromptTemplate {
  id: string
  workspaceId: string
  appId?: string
  promptKey: string
  name: string
  description?: string
  currentVersion: string
  status: 'active' | 'archived' | 'deprecated'
  tags?: Record<string, any>
  category?: string
  versionCount: number
  createdAt: string
  updatedAt: string
}

export interface PromptVersion {
  id: string
  templateId: string
  version: string
  content: string
  systemPrompt?: string
  variables?: Record<string, any>
  fewShotExamples?: Record<string, any>
  modelConfig?: Record<string, any>
  status: 'draft' | 'active' | 'deprecated'
  isDefault: boolean
  trafficPercentage: number
  changeLog?: string
  createdAt: string
}

// 统计
export interface DashboardStats {
  totalTokens: number
  totalCalls: number
  activeUsers: number
  avgLatency: number
}

export interface TrendData {
  date: string
  value: number
}

export interface ModelUsage {
  model: string
  provider: string
  tokens: number
  calls: number
  percentage: number
}

// 人工审批类型
export interface HumanApproval {
  id: string
  executionId: string
  workflowId: string
  nodeId: string
  nodeName?: string
  approvalType: string
  status: string
  title?: string
  description?: string
  pendingData?: Record<string, any>
  resultData?: Record<string, any>
  comment?: string
  approverId?: string
  approverName?: string
  approvedAt?: string
  timeoutMinutes?: number
  timeoutAction?: string
  createdAt: string
  updatedAt: string
}

// 审批请求
export interface ApprovalRequest {
  comment?: string
  modifiedData?: Record<string, any>
}

// 编辑请求
export interface EditRequest {
  editedData: Record<string, any>
  comment?: string
}

// 设备类型
export interface Equipment {
  id: string
  name: string
  equipmentCode?: string
  model?: string
  manufacturer?: string
  location?: string
  purchaseDate?: string
  description?: string
  technicalParams?: Record<string, any>
  status?: string
  faultCount?: number
  workspaceId?: string
  createdAt?: string
  updatedAt?: string
}

// 故障案例类型
export interface FaultCase {
  id: string
  workspaceId?: string
  equipmentId: string
  diagnosisRequestId?: string
  title: string
  description?: string
  status: 'PENDING_DIAGNOSIS' | 'IN_PROGRESS' | 'TO_VERIFY' | 'CLOSED' | string
  riskLevel?: 'LOW' | 'MEDIUM' | 'HIGH' | string
  sopProgress?: number
  sopSteps?: Array<Record<string, any>>
  recommendedParts?: string[]
  citations?: Array<Record<string, any>>
  workflowExecutionId?: string
  diagnosisConfidence?: number
  diagnosisExplanation?: string
  agentCallChain?: string
  diagnosisRating?: number
  workOrderId?: string
  createdAt?: string
  updatedAt?: string
}
