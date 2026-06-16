import React from 'react'
import {
  CustomerServiceOutlined,
  FileTextOutlined,
  CodeOutlined,
  TranslationOutlined,
  BulbOutlined,
  TeamOutlined,
  ShopOutlined,
  MedicineBoxOutlined,
  ReadOutlined,
  ToolOutlined,
} from '@ant-design/icons'

export interface AppTemplate {
  id: string
  name: string
  nameEn: string
  description: string
  category: string
  icon: React.ReactNode
  color: string
  tags: string[]
  features: string[]
  useCases: string[]
  defaultModel: string
  workflowConfig?: any
  promptTemplate?: string
  recommended?: boolean
  difficulty: 'beginner' | 'intermediate' | 'advanced'
}

export const APP_TEMPLATES: AppTemplate[] = [
  {
    id: 'customer-service',
    name: '智能客服助手',
    nameEn: 'Customer Service Bot',
    description: '基于知识库的智能客服机器人，支持多轮对话和知识检索',
    category: '客户服务',
    icon: <CustomerServiceOutlined />,
    color: '#1890ff',
    tags: ['客服', '对话', '知识库'],
    features: ['知识库检索', '多轮对话', '意图识别', '工单对接'],
    useCases: ['电商客服', '企业客服', '在线咨询'],
    defaultModel: 'qwen-max',
    recommended: true,
    difficulty: 'beginner',
    promptTemplate: `你是一个专业的客服助手，请基于以下知识库内容回答用户问题。
如果知识库中没有相关信息，请诚实地告诉用户你不知道，不要编造答案。

知识库内容：
{{knowledge}}

用户问题：{{query}}`,
  },
  {
    id: 'document-assistant',
    name: '文档分析助手',
    nameEn: 'Document Analysis Assistant',
    description: '智能文档分析工具，支持文档摘要、问答和信息提取',
    category: '效率工具',
    icon: <FileTextOutlined />,
    color: '#52c41a',
    tags: ['文档', '分析', '摘要'],
    features: ['文档解析', '智能摘要', '信息提取', '问答'],
    useCases: ['论文阅读', '合同分析', '报告处理'],
    defaultModel: 'qwen-max',
    recommended: true,
    difficulty: 'beginner',
  },
  {
    id: 'code-assistant',
    name: '代码助手',
    nameEn: 'Code Assistant',
    description: '智能代码助手，支持代码生成、解释、优化和 Bug 修复',
    category: '开发工具',
    icon: <CodeOutlined />,
    color: '#722ed1',
    tags: ['代码', '开发', '编程'],
    features: ['代码生成', '代码解释', 'Bug修复', '代码优化'],
    useCases: ['代码开发', '代码审查', '学习编程'],
    defaultModel: 'qwen-max',
    recommended: true,
    difficulty: 'intermediate',
    promptTemplate: `你是一个专业的编程助手。请帮助用户解决编程相关的问题。

规则：
1. 提供清晰、高效的代码解决方案
2. 解释代码的工作原理
3. 如果有更好的实现方式，给出建议
4. 注意代码的安全性和性能

用户问题：{{query}}`,
  },
  {
    id: 'translator',
    name: '翻译助手',
    nameEn: 'Translation Assistant',
    description: '多语言翻译工具，支持专业术语翻译和润色',
    category: '效率工具',
    icon: <TranslationOutlined />,
    color: '#13c2c2',
    tags: ['翻译', '多语言', '润色'],
    features: ['多语言翻译', '专业术语', '文档翻译', '润色优化'],
    useCases: ['文档翻译', '论文翻译', '商务沟通'],
    defaultModel: 'qwen-max',
    difficulty: 'beginner',
  },
  {
    id: 'creative-writing',
    name: '创意写作助手',
    nameEn: 'Creative Writing Assistant',
    description: '帮助用户进行创意写作，包括文章、故事、文案等',
    category: '内容创作',
    icon: <BulbOutlined />,
    color: '#fa8c16',
    tags: ['写作', '创意', '文案'],
    features: ['文章生成', '故事创作', '文案撰写', '风格调整'],
    useCases: ['内容营销', '小说创作', '广告文案'],
    defaultModel: 'qwen-max',
    difficulty: 'beginner',
  },
  {
    id: 'hr-assistant',
    name: 'HR 助手',
    nameEn: 'HR Assistant',
    description: '人力资源智能助手，支持简历筛选、面试问题生成等',
    category: '企业服务',
    icon: <TeamOutlined />,
    color: '#eb2f96',
    tags: ['HR', '招聘', '培训'],
    features: ['简历分析', '面试问题', '员工培训', '政策问答'],
    useCases: ['招聘流程', '员工培训', 'HR咨询'],
    defaultModel: 'qwen-max',
    difficulty: 'intermediate',
  },
  {
    id: 'sales-assistant',
    name: '销售助手',
    nameEn: 'Sales Assistant',
    description: '智能销售助手，支持客户分析、话术建议和商机管理',
    category: '销售',
    icon: <ShopOutlined />,
    color: '#fa541c',
    tags: ['销售', '客户', '商机'],
    features: ['客户分析', '话术建议', '商机追踪', '销售培训'],
    useCases: ['客户跟进', '销售培训', '商机管理'],
    defaultModel: 'qwen-max',
    difficulty: 'intermediate',
  },
  {
    id: 'medical-assistant',
    name: '医疗问答助手',
    nameEn: 'Medical Q&A Assistant',
    description: '医疗健康领域的智能问答助手，提供健康咨询建议',
    category: '医疗健康',
    icon: <MedicineBoxOutlined />,
    color: '#f5222d',
    tags: ['医疗', '健康', '问答'],
    features: ['健康咨询', '症状分析', '用药指导', '预约挂号'],
    useCases: ['在线问诊', '健康咨询', '患者教育'],
    defaultModel: 'qwen-max',
    difficulty: 'advanced',
    promptTemplate: `你是一个医疗健康助手。请注意：

重要声明：
1. 你不是真正的医生，你的建议仅供参考
2. 对于严重症状，请建议用户及时就医
3. 不要做出确切的诊断
4. 用药建议请用户咨询专业医生

用户问题：{{query}}`,
  },
  {
    id: 'education-assistant',
    name: '教育辅导助手',
    nameEn: 'Education Assistant',
    description: '智能教育辅导工具，支持答疑、题目讲解和学习规划',
    category: '教育',
    icon: <ReadOutlined />,
    color: '#2f54eb',
    tags: ['教育', '学习', '辅导'],
    features: ['智能答疑', '题目讲解', '学习规划', '知识图谱'],
    useCases: ['在线教育', '作业辅导', '考试准备'],
    defaultModel: 'qwen-max',
    recommended: true,
    difficulty: 'intermediate',
  },
  {
    id: 'tool-agent',
    name: '工具调用 Agent',
    nameEn: 'Tool Agent',
    description: '支持多工具调用的智能 Agent，可根据用户意图自动选择工具',
    category: 'Agent',
    icon: <ToolOutlined />,
    color: '#595959',
    tags: ['Agent', '工具', '自动化'],
    features: ['工具调用', '任务分解', '多步骤执行', '结果整合'],
    useCases: ['自动化任务', '数据查询', '系统集成'],
    defaultModel: 'qwen-max',
    difficulty: 'advanced',
  },
]

export const TEMPLATE_CATEGORIES = [
  { key: 'all', name: '全部', icon: null },
  { key: '客户服务', name: '客户服务', icon: <CustomerServiceOutlined /> },
  { key: '效率工具', name: '效率工具', icon: <FileTextOutlined /> },
  { key: '开发工具', name: '开发工具', icon: <CodeOutlined /> },
  { key: '内容创作', name: '内容创作', icon: <BulbOutlined /> },
  { key: '企业服务', name: '企业服务', icon: <TeamOutlined /> },
  { key: 'Agent', name: 'Agent', icon: <ToolOutlined /> },
]

export const getTemplateById = (id: string): AppTemplate | undefined => {
  return APP_TEMPLATES.find(t => t.id === id)
}

export const getTemplatesByCategory = (category: string): AppTemplate[] => {
  if (category === 'all') return APP_TEMPLATES
  return APP_TEMPLATES.filter(t => t.category === category)
}

export const getRecommendedTemplates = (): AppTemplate[] => {
  return APP_TEMPLATES.filter(t => t.recommended)
}
