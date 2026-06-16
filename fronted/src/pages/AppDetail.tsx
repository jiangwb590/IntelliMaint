import React, { useEffect, useState, useRef } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import {
  Card,
  Button,
  Tabs,
  Form,
  Input,
  Select,
  Slider,
  Switch,
  message,
  Spin,
  Tag,
  Collapse,
  Row,
  Col,
  Divider,
  Tooltip,
  Modal,
  List,
  Avatar,
  Space,
  Popconfirm,
  Badge,
  Drawer,
  Typography,
  Alert,
} from 'antd'
import {
  ArrowLeftOutlined,
  SaveOutlined,
  PlayCircleOutlined,
  SettingOutlined,
  RobotOutlined,
  DatabaseOutlined,
  ToolOutlined,
  ShareAltOutlined,
  PlusOutlined,
  UserOutlined,
  ClockCircleOutlined,
  CheckCircleOutlined,
  CopyOutlined,
  DeleteOutlined,
  SyncOutlined,
  BookOutlined,
  AudioOutlined,
  AudioMutedOutlined,
  MessageOutlined,
  SendOutlined,
  HistoryOutlined,
  DatabaseFilled,
  FileTextOutlined,
} from '@ant-design/icons'
import type { App, KnowledgeBase, Workflow, Plugin } from '@/types'
import { appApi, PublishChannel, WechatConfig, FeishuConfig } from '@/services/appApi'
import { knowledgeApi } from '@/services/knowledgeApi'
import { workflowApi } from '@/services/workflowApi'
import { pluginApi } from '@/services/pluginApi'
import { aiApi } from '@/services/aiApi'
import { promptApi } from '@/services/promptApi'
import { useAuthStore } from '@/store/authStore'
import MemoryManager from '@/components/MemoryManager'
import AppStatistics from '@/components/AppStatistics'
import styles from './AppDetail.module.css'

const { TextArea } = Input
const { Option } = Select
const { Panel } = Collapse

// 模型配置类型
interface ModelConfig {
  provider: string
  model: string
  temperature: number
  topP: number
  presencePenalty: number
  frequencyPenalty: number
  maxTokens: number
  contextWindow: number
}

// 对话消息类型
interface ChatMessage {
  id: string
  role: 'user' | 'assistant'
  content: string
  time: string
  tokens?: number
}

const AppDetail: React.FC = () => {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const user = useAuthStore((state) => state.user)
  const [app, setApp] = useState<App | null>(null)
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [form] = Form.useForm()
  const [activeTab, setActiveTab] = useState('编排')
  const [autoSaveTime, setAutoSaveTime] = useState<string>('')

  // 发布渠道
  const [publishChannels, setPublishChannels] = useState<PublishChannel[]>([])
  const [channelsLoading, setChannelsLoading] = useState(false)
  const [wechatModalOpen, setWechatModalOpen] = useState(false)
  const [feishuModalOpen, setFeishuModalOpen] = useState(false)
  const [wechatConfig, setWechatConfig] = useState<WechatConfig>({ appId: '', appSecret: '', token: '' })
  const [feishuConfig, setFeishuConfig] = useState<FeishuConfig>({ appId: '', appSecret: '' })

  // 模型配置
  const [modelConfig, setModelConfig] = useState<ModelConfig>({
    provider: 'dashscope',
    model: 'qwen-max',
    temperature: 0.7,
    topP: 0.9,
    presencePenalty: 0,
    frequencyPenalty: 0,
    maxTokens: 2048,
    contextWindow: 10,
  })
  const [modelModalOpen, setModelModalOpen] = useState(false)

  // 应用配置
  const [systemPrompt, setSystemPrompt] = useState('')
  const [openingMessage, setOpeningMessage] = useState('')
  const [openingQuestions, setOpeningQuestions] = useState<string[]>([])
  const [newQuestion, setNewQuestion] = useState('')

  // 功能开关
  const [longTermMemory, setLongTermMemory] = useState(false)
  const [questionSuggestion, setQuestionSuggestion] = useState(true)
  const [voiceInput, setVoiceInput] = useState(false)
  const [voiceOutput, setVoiceOutput] = useState(false)

  // 内容审查
  const [contentReviewEnabled, setContentReviewEnabled] = useState(false)
  const [inputReviewEnabled, setInputReviewEnabled] = useState(true)
  const [outputReviewEnabled, setOutputReviewEnabled] = useState(true)
  const [sensitiveWords, setSensitiveWords] = useState<string[]>([])
  const [newSensitiveWord, setNewSensitiveWord] = useState('')
  const [reviewAction, setReviewAction] = useState<'block' | 'replace' | 'warn'>('block')

  // 知识库
  const [knowledgeBases, setKnowledgeBases] = useState<KnowledgeBase[]>([])
  const [selectedKnowledgeBases, setSelectedKnowledgeBases] = useState<string[]>([])
  const [knowledgeModalOpen, setKnowledgeModalOpen] = useState(false)

  // 工作流
  const [workflows, setWorkflows] = useState<Workflow[]>([])
  const [selectedWorkflows, setSelectedWorkflows] = useState<string[]>([])

  // 插件
  const [plugins, setPlugins] = useState<Plugin[]>([])
  const [installedPlugins, setInstalledPlugins] = useState<any[]>([]) // 已安装插件配置信息
  const [selectedPlugins, setSelectedPlugins] = useState<string[]>([])
  const [pluginModalOpen, setPluginModalOpen] = useState(false)
  
  // 插件 API Key 配置
  const [pluginConfigModalOpen, setPluginConfigModalOpen] = useState(false)
  const [currentPluginForConfig, setCurrentPluginForConfig] = useState<Plugin | null>(null)
  const [pluginApiKey, setPluginApiKey] = useState('')

  // Prompt 模板
  const [promptTemplates, setPromptTemplates] = useState<any[]>([])
  const [selectedPromptTemplateId, setSelectedPromptTemplateId] = useState<string>('')
  const [promptVersion, setPromptVersion] = useState<string>('')
  const [promptVariables, setPromptVariables] = useState<Record<string, any>>({})
  const [pluginConfigLoading, setPluginConfigLoading] = useState(false)

  // 调试对话
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([])
  const [conversationId, setConversationId] = useState<string | null>(null)
  const [inputMessage, setInputMessage] = useState('')
  const [chatLoading, setChatLoading] = useState(false)
  const chatEndRef = useRef<HTMLDivElement>(null)
  
  // 建议问题
  const [suggestedQuestions, setSuggestedQuestions] = useState<string[]>([])
  const [loadingSuggestions, setLoadingSuggestions] = useState(false)
  
  // 长期记忆管理弹窗
  const [memoryModalOpen, setMemoryModalOpen] = useState(false)
  
  // 发布历史
  const [publishHistoryOpen, setPublishHistoryOpen] = useState(false)
  const [publishHistory, setPublishHistory] = useState<any[]>([])
  const [publishHistoryLoading, setPublishHistoryLoading] = useState(false)
  
  // 发布抽屉
  const [publishDrawerOpen, setPublishDrawerOpen] = useState(false)

  useEffect(() => {
    if (id) {
      fetchAppDetail(id)
      fetchKnowledgeBases()
      fetchWorkflows()
      fetchPlugins()
      fetchPromptTemplates()
    }
  }, [id])

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [chatMessages])

  // 打开发布抽屉时加载发布历史
  useEffect(() => {
    if (publishDrawerOpen && id) {
      fetchPublishHistory()
    }
  }, [publishDrawerOpen, id])

  // 切换到发布配置Tab时加载发布渠道
  useEffect(() => {
    if (activeTab === '发布配置' && id) {
      fetchPublishChannels()
    }
  }, [activeTab, id])

  // 获取知识库列表
  const fetchKnowledgeBases = async () => {
    try {
      const response = await knowledgeApi.getKnowledgeBases()
      setKnowledgeBases(response.content || [])
    } catch (error) {
      console.error('Failed to fetch knowledge bases:', error)
    }
  }

  // 获取工作流列表
  const fetchWorkflows = async () => {
    try {
      const response = await workflowApi.getWorkflows()
      setWorkflows(response.content || [])
    } catch (error) {
      console.error('Failed to fetch workflows:', error)
    }
  }

  // 获取已安装插件列表
  const fetchPlugins = async () => {
    try {
      // 获取已安装插件配置信息
      const installedResponse = await pluginApi.getInstalledPlugins()
      const installedList = Array.isArray(installedResponse) ? installedResponse : []
      setInstalledPlugins(installedList)
      
      // 构建插件列表（从已安装记录中获取）
      const pluginList: Plugin[] = installedList.map((inst: any) => ({
        id: inst.pluginId,
        name: inst.pluginName,
        description: inst.pluginDescription || '',
        iconUrl: inst.pluginIcon,
        category: 'tool',
        status: 'active' as const,
        // 从安装记录判断是否已配置API Key
        hasApiKey: !!inst.apiKeyMask
      }))
      setPlugins(pluginList)
    } catch (error) {
      console.error('Failed to fetch installed plugins:', error)
      setPlugins([])
      setInstalledPlugins([])
    }
  }

  // 获取发布渠道
  const fetchPublishChannels = async () => {
    if (!id) return
    setChannelsLoading(true)
    try {
      const response = await appApi.getPublishChannels(id)
      setPublishChannels(response || [])
    } catch (error) {
      console.error('Failed to fetch publish channels:', error)
    } finally {
      setChannelsLoading(false)
    }
  }

  // 获取 Prompt 模板列表
  const fetchPromptTemplates = async () => {
    try {
      const response = await promptApi.list(0, 100)
      setPromptTemplates(response.list || response.content || [])
    } catch (error) {
      console.error('Failed to fetch prompt templates:', error)
    }
  }

  // 发布网页版渠道
  const handlePublishWeb = async () => {
    if (!id) return
    try {
      await appApi.publishWebChannel(id)
      message.success('网页版发布成功')
      fetchPublishChannels()
    } catch (error) {
      message.error('发布失败')
    }
  }

  // 重新生成网页版链接
  const handleRegenerateWeb = async () => {
    if (!id) return
    Modal.confirm({
      title: '确认重新生成',
      content: '重新生成后，原链接将失效，确定要继续吗？',
      onOk: async () => {
        try {
          await appApi.regenerateWebChannel(id)
          message.success('链接已重新生成')
          fetchPublishChannels()
        } catch (error) {
          message.error('重新生成失败')
        }
      }
    })
  }

  // 复制链接
  const handleCopyUrl = (url: string) => {
    navigator.clipboard.writeText(url)
    message.success('链接已复制')
  }

  // 配置微信公众号
  const handleConfigureWechat = () => {
    setWechatModalOpen(true)
  }

  // 保存微信公众号配置
  const handleSaveWechatConfig = async () => {
    if (!id) return
    try {
      await appApi.configureWechatChannel(id, wechatConfig)
      message.success('微信公众号配置成功')
      setWechatModalOpen(false)
      fetchPublishChannels()
    } catch (error) {
      message.error('配置失败')
    }
  }

  // 配置飞书
  const handleConfigureFeishu = () => {
    setFeishuModalOpen(true)
  }

  // 保存飞书配置
  const handleSaveFeishuConfig = async () => {
    if (!id) return
    try {
      await appApi.configureFeishuChannel(id, feishuConfig)
      message.success('飞书配置成功')
      setFeishuModalOpen(false)
      fetchPublishChannels()
    } catch (error) {
      message.error('配置失败')
    }
  }

  const fetchAppDetail = async (appId: string) => {
    setLoading(true)
    try {
      const response = await appApi.getApp(appId)
      setApp(response)
      
      // 加载模型配置
      if (response.modelConfig) {
        setModelConfig({
          provider: (response.modelConfig as any).provider || 'dashscope',
          model: (response.modelConfig as any).model || 'qwen-max',
          temperature: (response.modelConfig as any).temperature || 0.7,
          topP: (response.modelConfig as any).topP || 0.9,
          presencePenalty: (response.modelConfig as any).presencePenalty || 0,
          frequencyPenalty: (response.modelConfig as any).frequencyPenalty || 0,
          maxTokens: (response.modelConfig as any).maxTokens || 2048,
          contextWindow: (response.modelConfig as any).contextWindow || 10,
        })
      }
      
      // 加载其他配置
      if ((response as any).openingMessage) {
        setOpeningMessage((response as any).openingMessage)
      }
      if (response.metadata) {
        setSystemPrompt((response.metadata as any).systemPrompt || '')
        setOpeningQuestions((response.metadata as any).openingQuestions || [])
        setLongTermMemory((response.metadata as any).longTermMemory || false)
        setQuestionSuggestion((response.metadata as any).questionSuggestion ?? true)
        setVoiceInput((response.metadata as any).voiceInput || false)
        setVoiceOutput((response.metadata as any).voiceOutput || false)
        // 内容审查配置
        const reviewConfig = (response.metadata as any).contentReview || {}
        setContentReviewEnabled(reviewConfig.enabled || false)
        setInputReviewEnabled(reviewConfig.inputReview ?? true)
        setOutputReviewEnabled(reviewConfig.outputReview ?? true)
        setSensitiveWords(reviewConfig.sensitiveWords || [])
        setReviewAction(reviewConfig.action || 'block')
      }
      
      // 加载知识库
      if ((response as any).knowledgeBaseIds) {
        setSelectedKnowledgeBases((response as any).knowledgeBaseIds)
      }
      
      // 加载插件
      if ((response as any).pluginIds) {
        setSelectedPlugins((response as any).pluginIds)
      }
      
      // 加载工作流
      if ((response as any).workflowIds) {
        setSelectedWorkflows((response as any).workflowIds)
      } else if (response.workflowId) {
        // 兼容旧的单工作流字段
        setSelectedWorkflows([response.workflowId])
      }
      
      // 加载 Prompt 模板配置
      if ((response as any).promptTemplateId) {
        setSelectedPromptTemplateId((response as any).promptTemplateId)
      }
      if ((response as any).promptVersion) {
        setPromptVersion((response as any).promptVersion)
      }
      if ((response as any).promptVariables) {
        setPromptVariables((response as any).promptVariables)
      }
      
      setAutoSaveTime(new Date().toLocaleTimeString())
    } catch (error) {
      message.error('获取应用详情失败')
    } finally {
      setLoading(false)
    }
  }

  // 保存应用配置
  const handleSave = async () => {
    if (!id) return
    setSaving(true)
    try {
      await appApi.updateApp(id, {
        name: app?.name,
        description: app?.description,
        modelConfig: modelConfig as any,
        knowledgeBaseIds: selectedKnowledgeBases,
        pluginIds: selectedPlugins,
        workflowIds: selectedWorkflows,
        openingMessage,
        promptTemplateId: selectedPromptTemplateId || undefined,
        promptVersion: promptVersion || undefined,
        promptVariables: Object.keys(promptVariables).length > 0 ? promptVariables : undefined,
        metadata: {
          systemPrompt,
          openingQuestions,
          longTermMemory,
          questionSuggestion,
          voiceInput,
          voiceOutput,
          contentReview: {
            enabled: contentReviewEnabled,
            inputReview: inputReviewEnabled,
            outputReview: outputReviewEnabled,
            sensitiveWords,
            action: reviewAction,
          },
        },
      } as any)
      setAutoSaveTime(new Date().toLocaleTimeString())
      message.success('保存成功')
    } catch (error) {
      message.error('保存失败')
    } finally {
      setSaving(false)
    }
  }

  // 发布应用
  const handlePublish = async () => {
    if (!id) return
    setSaving(true)
    try {
      // 先保存配置
      await appApi.updateApp(id, {
        name: app?.name,
        description: app?.description,
        modelConfig: modelConfig as any,
        knowledgeBaseIds: selectedKnowledgeBases,
        pluginIds: selectedPlugins,
        workflowIds: selectedWorkflows,
        openingMessage,
        metadata: {
          systemPrompt,
          openingQuestions,
          longTermMemory,
          questionSuggestion,
          voiceInput,
          voiceOutput,
          contentReview: {
            enabled: contentReviewEnabled,
            inputReview: inputReviewEnabled,
            outputReview: outputReviewEnabled,
            sensitiveWords,
            action: reviewAction,
          },
        },
      })
      // 再发布
      await appApi.publishApp(id)
      message.success('应用已发布')
      fetchAppDetail(id)
    } catch (error) {
      message.error('发布失败')
    } finally {
      setSaving(false)
    }
  }

  // 取消发布
  const handleUnpublish = async () => {
    if (!id) return
    try {
      await appApi.unpublishApp(id)
      message.success('已取消发布')
      fetchAppDetail(id)
    } catch (error) {
      message.error('操作失败')
    }
  }

  // 发布更新
  const handlePublishUpdate = async () => {
    if (!id) return
    setSaving(true)
    try {
      // 先保存配置
      await appApi.updateApp(id, {
        name: app?.name,
        description: app?.description,
        modelConfig: modelConfig as any,
        knowledgeBaseIds: selectedKnowledgeBases,
        pluginIds: selectedPlugins,
        workflowIds: selectedWorkflows,
        openingMessage,
        metadata: {
          systemPrompt,
          openingQuestions,
          longTermMemory,
          questionSuggestion,
          voiceInput,
          voiceOutput,
          contentReview: {
            enabled: contentReviewEnabled,
            inputReview: inputReviewEnabled,
            outputReview: outputReviewEnabled,
            sensitiveWords,
            action: reviewAction,
          },
        },
      })
      // 再发布
      await appApi.publishApp(id)
      message.success('发布成功')
      setPublishDrawerOpen(false)
      fetchAppDetail(id)
      fetchPublishHistory()
    } catch (error) {
      message.error('发布失败')
    } finally {
      setSaving(false)
    }
  }

  // 恢复到上一版本
  const handleRestore = async () => {
    if (!id || publishHistory.length < 2) {
      message.warning('没有可恢复的版本')
      return
    }
    try {
      // 获取上一个版本的配置
      const prevVersion = publishHistory[1] // 第二个是最新的上一个版本
      if (prevVersion?.modelConfig) {
        const config = JSON.parse(prevVersion.modelConfig)
        setModelConfig({
          provider: config.provider || 'dashscope',
          model: config.model || 'qwen-max',
          temperature: config.temperature || 0.7,
          topP: config.topP || 0.9,
          presencePenalty: config.presencePenalty || 0,
          frequencyPenalty: config.frequencyPenalty || 0,
          maxTokens: config.maxTokens || 2048,
          contextWindow: config.contextWindow || 4096,
        })
      }
      message.success('已恢复到上一版本配置')
      setPublishDrawerOpen(false)
    } catch (error) {
      message.error('恢复失败')
    }
  }

  // 发送调试消息（流式）
  const handleSendMessage = async () => {
    if (!inputMessage.trim()) return
    
    const userMessage: ChatMessage = {
      id: Date.now().toString(),
      role: 'user',
      content: inputMessage,
      time: new Date().toLocaleTimeString(),
    }
    
    setChatMessages(prev => [...prev, userMessage])
    const currentInput = inputMessage
    setInputMessage('')
    setChatLoading(true)
    
    // 创建一个空的 AI 消息占位
    const assistantMessageId = (Date.now() + 1).toString()
    const assistantMessage: ChatMessage = {
      id: assistantMessageId,
      role: 'assistant',
      content: '',
      time: new Date().toLocaleTimeString(),
    }
    setChatMessages(prev => [...prev, assistantMessage])
    
    // 使用流式接口 - 后端会根据系统提示词自动判断是否调用 Agent
    const abort = aiApi.debugChatStream(
      {
        appId: id!,
        conversationId: conversationId || undefined,
        content: currentInput,
        systemPrompt: systemPrompt || undefined,
        model: modelConfig.model,
        temperature: modelConfig.temperature,
        maxTokens: modelConfig.maxTokens,
        enableLongTermMemory: longTermMemory,
        contentReview: {
          enabled: contentReviewEnabled,
          inputReview: inputReviewEnabled,
          outputReview: outputReviewEnabled,
          sensitiveWords,
          action: reviewAction,
        },
      },
      // onChunk - 每次收到新的内容块
      (chunk: string) => {
        console.log('[onChunk] 收到 chunk:', chunk)
        setChatMessages(prev => {
          const updated = prev.map((msg, idx) => {
            if (idx === prev.length - 1 && msg.role === 'assistant') {
              return { ...msg, content: msg.content + chunk }
            }
            return msg
          })
          console.log('[onChunk] 更新后最后消息长度:', updated[updated.length - 1]?.content?.length)
          return updated
        })
      },
      // onComplete - 流式传输完成
      () => {
        setChatLoading(false)
        
        // 生成建议问题
        if (questionSuggestion) {
          // 获取最新的 AI 回复内容
          setChatMessages(prev => {
            const lastMsg = prev[prev.length - 1]
            if (lastMsg.role === 'assistant' && lastMsg.content) {
              generateSuggestions(currentInput, lastMsg.content)
            }
            return prev
          })
        }
      },
      // onError - 发生错误
      (error: Error) => {
        message.error(error.message || '对话失败，请稍后重试')
        setChatLoading(false)
        // 移除空的 AI 消息
        setChatMessages(prev => prev.filter(m => m.id !== assistantMessageId))
      }
    )
  }

  // 生成建议问题
  const generateSuggestions = async (userMessage: string, assistantMessage: string) => {
    if (!id || !questionSuggestion) return
    
    setLoadingSuggestions(true)
    try {
      const response = await promptApi.generateSuggestions({
        appId: id,
        conversationId: conversationId || undefined,
        lastUserMessage: userMessage,
        lastAssistantMessage: assistantMessage,
      })
      setSuggestedQuestions(response.questions || [])
    } catch (error) {
      console.error('生成建议问题失败:', error)
      setSuggestedQuestions([])
    } finally {
      setLoadingSuggestions(false)
    }
  }

  // 点击建议问题
  const handleSuggestionClick = (question: string) => {
    setInputMessage(question)
    setSuggestedQuestions([])
  }

  // 格式化相对时间
  const formatRelativeTime = (dateStr: string) => {
    if (!dateStr) return '未知'
    const date = new Date(dateStr)
    const now = new Date()
    const diff = now.getTime() - date.getTime()
    const minutes = Math.floor(diff / 60000)
    const hours = Math.floor(diff / 3600000)
    const days = Math.floor(diff / 86400000)
    
    if (minutes < 1) return '刚刚'
    if (minutes < 60) return `${minutes} 分钟前`
    if (hours < 24) return `${hours} 小时前`
    if (days < 7) return `${days} 天前`
    return date.toLocaleDateString()
  }

  // 清空对话
  const handleClearChat = () => {
    if (chatMessages.length === 0) return
    Modal.confirm({
      title: '确认清空对话',
      content: '确定要清空当前对话记录吗？此操作不可恢复。',
      okText: '确认清空',
      cancelText: '取消',
      okType: 'danger',
      onOk: () => {
        setChatMessages([])
        setConversationId(null)
        setSuggestedQuestions([])
        message.success('对话已清空')
      }
    })
  }

  // 获取发布历史
  const fetchPublishHistory = async () => {
    if (!id) return
    setPublishHistoryLoading(true)
    try {
      const response = await appApi.getPublishHistory(id, 0, 20)
      setPublishHistory(response.content || [])
    } catch (error) {
      console.error('获取发布历史失败:', error)
    } finally {
      setPublishHistoryLoading(false)
    }
  }

  // 打开发布历史弹窗
  const openPublishHistory = () => {
    setPublishHistoryOpen(true)
    fetchPublishHistory()
  }

  // 添加开场白问题
  const handleAddQuestion = () => {
    if (newQuestion.trim()) {
      setOpeningQuestions(prev => [...prev, newQuestion.trim()])
      setNewQuestion('')
    }
  }

  // 删除开场白问题
  const handleRemoveQuestion = (index: number) => {
    setOpeningQuestions(prev => prev.filter((_, i) => i !== index))
  }

  // 获取模型显示名称
  const getModelDisplayName = () => {
    const modelNames: Record<string, string> = {
      'qwen-turbo': '通义千问 Turbo',
      'qwen-plus': '通义千问 Plus',
      'qwen-max': '通义千问 Max',
      'gpt-3.5-turbo': 'GPT-3.5 Turbo',
      'gpt-4': 'GPT-4',
      'gpt-4o': 'GPT-4o',
    }
    return modelNames[modelConfig.model] || modelConfig.model
  }

  return (
    <div className={styles.container}>
      {/* 顶部导航 */}
      <div className={styles.header}>
        <div className={styles.headerLeft}>
          <Button 
            type="text" 
            icon={<ArrowLeftOutlined />} 
            onClick={() => navigate('/my-apps')}
            className={styles.backBtn}
          />
          <div className={styles.headerInfo}>
            <div className={styles.appTitle}>
              <RobotOutlined className={styles.appIcon} />
              <span>{app?.name || '应用编排'}</span>
            </div>
            <div className={styles.appMeta}>
              <UserOutlined /> {user?.name || '个人空间'}
              <Divider type="vertical" />
              <Tag color={app?.status === 'published' ? 'green' : 'default'}>
                {app?.status === 'published' ? '已发布' : '草稿'}
              </Tag>
            </div>
          </div>
        </div>
        
        <div className={styles.headerCenter}>
          <Tabs activeKey={activeTab} onChange={setActiveTab} className={styles.headerTabs}>
            <Tabs.TabPane tab="编排" key="编排" />
            <Tabs.TabPane tab="发布配置" key="发布配置" />
            <Tabs.TabPane tab="统计分析" key="统计分析" />
          </Tabs>
        </div>
        
        <div className={styles.headerRight}>
          {autoSaveTime && (
            <span className={styles.saveTime}>
              <CheckCircleOutlined style={{ color: '#52c41a', marginRight: 4 }} />
              已自动保存 {autoSaveTime}
            </span>
          )}
          <Button type="primary" onClick={() => setPublishDrawerOpen(true)} loading={saving}>
            发布
          </Button>
        </div>
      </div>

      <div className={styles.mainContent}>
        {loading ? (
          <div className={styles.loadingContainer}>
            <Spin size="large" />
          </div>
        ) : activeTab === '发布配置' ? (
          // 发布配置页面
          <div className={styles.publishConfigPage}>
            <Alert
              message="如应用访问链接或二维码意外泄露，请及时重新生成或进行停止分发，避免资源出现异常消耗"
              type="info"
              showIcon
              style={{ marginBottom: 24 }}
            />
            
            <Spin spinning={channelsLoading}>
              <List
                itemLayout="horizontal"
                dataSource={[
                  { type: 'web', name: '网页版', desc: '可通过访问PC网页立即开始对话。', icon: '🌐' },
                  { type: 'wechat', name: '微信公众号（订阅号、服务号）', desc: '接入微信公众号，自动回复用户消息，助力高效私域运营', icon: '💬' },
                  { type: 'feishu', name: '飞书（Bot群聊机器人）', desc: '在飞书中直接 @Bot 对话，提高工作生产力', icon: '🚀' },
                ]}
                renderItem={(channel) => {
                  const channelData = publishChannels.find(c => c.channelType === channel.type)
                  const isPublished = channelData?.status === 'published'
                  const isConfigured = channelData?.status === 'configured'
                  
                  return (
                    <List.Item
                      actions={[
                        // 状态
                        <Tag key="status" color={isPublished ? 'green' : 'default'}>
                          {isPublished ? '✓ 已发布' : isConfigured ? '已配置' : '未配置'}
                        </Tag>,
                        // 操作
                        <Space key="actions">
                          {channel.type === 'web' && (
                            <>
                              {channelData?.accessUrl && (
                                <Space>
                                  <Typography.Text 
                                    copyable={{ text: channelData.accessUrl.startsWith('http') ? channelData.accessUrl : `${window.location.origin}${channelData.accessUrl}` }}
                                    style={{ color: '#1890ff', maxWidth: 280, overflow: 'hidden', textOverflow: 'ellipsis' }}
                                  >
                                    {channelData.accessUrl.startsWith('http') ? channelData.accessUrl : `${window.location.origin}${channelData.accessUrl}`}
                                  </Typography.Text>
                                  <Button 
                                    type="primary" 
                                    icon={<SyncOutlined />}
                                    onClick={handleRegenerateWeb}
                                  >
                                    重新生成
                                  </Button>
                                  <Button 
                                    onClick={() => {
                                      const url = channelData?.accessUrl || ''
                                      window.open(url.startsWith('http') ? url : `${window.location.origin}${url}`, '_blank')
                                    }}
                                  >
                                    立即访问
                                  </Button>
                                </Space>
                              )}
                              {!channelData?.accessUrl && (
                                <Button 
                                  type="primary" 
                                  icon={<PlayCircleOutlined />}
                                  onClick={handlePublishWeb}
                                >
                                  立即发布
                                </Button>
                              )}
                            </>
                          )}
                          {channel.type === 'wechat' && (
                            <Button 
                              type="primary" 
                              icon={<SettingOutlined />}
                              onClick={handleConfigureWechat}
                            >
                              {isConfigured ? '重新配置' : '立即配置'}
                            </Button>
                          )}
                          {channel.type === 'feishu' && (
                            <Button 
                              type="primary" 
                              icon={<SettingOutlined />}
                              onClick={handleConfigureFeishu}
                            >
                              {isConfigured ? '重新配置' : '立即配置'}
                            </Button>
                          )}
                        </Space>
                      ]}
                    >
                      <List.Item.Meta
                        avatar={<span style={{ fontSize: 28 }}>{channel.icon}</span>}
                        title={<span style={{ fontWeight: 500 }}>{channel.name}</span>}
                        description={<span style={{ color: '#8c8c8c', fontSize: 13 }}>{channel.desc}</span>}
                      />
                    </List.Item>
                  )
                }}
              />
            </Spin>
          </div>
        ) : activeTab === '统计分析' ? (
          // 统计分析页面
          <div className={styles.statsPage}>
            {id && <AppStatistics appId={id} />}
          </div>
        ) : (
          <>
            {/* 左侧配置区 */}
            <div className={styles.configPanel}>
            {/* 应用与回复逻辑 */}
            <Card className={styles.configCard}>
              <div className={styles.cardHeader}>
                <span className={styles.cardTitle}>应用与回复逻辑</span>
                <Button type="link" size="small" icon={<SyncOutlined />}>优化</Button>
              </div>
              <TextArea
                className={styles.promptInput}
                rows={12}
                value={systemPrompt}
                onChange={(e) => setSystemPrompt(e.target.value)}
                placeholder={`## 角色
你是一个智能聊天机器人...

## 技能
### 技能1: 日常交流
- 规则1: ...
- 规则2: ...

## 限制
- 限制1: ...
- 限制2: ...`}
              />
              
              {/* Prompt 模板选择 */}
              <div style={{ marginTop: 16 }}>
                <div style={{ marginBottom: 8, fontWeight: 500 }}>Prompt 模板</div>
                <Select
                  style={{ width: '100%' }}
                  placeholder="选择 Prompt 模板（可选）"
                  value={selectedPromptTemplateId || undefined}
                  onChange={(value) => {
                    setSelectedPromptTemplateId(value)
                    const template = promptTemplates.find((t: any) => t.id === value)
                    if (template && template.variables) {
                      setPromptVariables(template.variables)
                    }
                  }}
                  allowClear
                  showSearch
                  optionFilterProp="children"
                >
                  {promptTemplates.map((template: any) => (
                    <Option key={template.id} value={template.id}>
                      {template.name} ({template.promptKey})
                    </Option>
                  ))}
                </Select>
                
                {selectedPromptTemplateId && (
                  <>
                    <div style={{ marginTop: 8, marginBottom: 4, fontSize: 12, color: '#666' }}>
                      版本（可选）
                    </div>
                    <Input
                      placeholder="留空使用默认版本"
                      value={promptVersion}
                      onChange={(e) => setPromptVersion(e.target.value)}
                    />
                    
                    <div style={{ marginTop: 8, marginBottom: 4, fontSize: 12, color: '#666' }}>
                      变量覆盖（JSON 格式）
                    </div>
                    <TextArea
                      rows={3}
                      placeholder='{"key": "value"}'
                      value={JSON.stringify(promptVariables, null, 2)}
                      onChange={(e) => {
                        try {
                          setPromptVariables(JSON.parse(e.target.value))
                        } catch (_e) {
                          // 忽略解析错误
                        }
                      }}
                    />
                  </>
                )}
              </div>
            </Card>

            {/* 应用能力 */}
            <Card className={styles.configCard}>
              <div className={styles.cardHeader}>
                <span className={styles.cardTitle}>应用能力</span>
              </div>
              
              <Collapse defaultActiveKey={['plugins', 'agent', 'knowledge', 'memory', 'opening']} ghost>
                {/* 扩展插件 */}
                <Panel header="扩展插件" key="plugins" extra={
                  <Button type="link" size="small" icon={<PlusOutlined />} onClick={(e) => { e.stopPropagation(); setPluginModalOpen(true) }} disabled={plugins.length === 0}>添加</Button>
                }>
                  <List
                    dataSource={plugins.filter(p => selectedPlugins.includes(p.id))}
                    locale={{ emptyText: '暂无插件' }}
                    renderItem={item => {
                      const installed = installedPlugins.find((i: any) => i.pluginId === item.id)
                      const hasApiKey = installed?.apiKeyMask
                      
                      return (
                        <List.Item className={styles.abilityItem}>
                          <div className={styles.abilityInfo}>
                            <ToolOutlined className={styles.abilityIcon} />
                            <div>
                              <div className={styles.abilityName}>
                                {item.name}
                                {hasApiKey && (
                                  <Tag color="success" style={{ marginLeft: 8, fontSize: 12 }}>已配置</Tag>
                                )}
                              </div>
                              <div className={styles.abilityDesc}>{item.description}</div>
                            </div>
                          </div>
                          <Space>
                            {!hasApiKey && (
                              <Button 
                                type="text" 
                                icon={<SettingOutlined />} 
                                onClick={() => {
                                  setCurrentPluginForConfig(item)
                                  setPluginApiKey('')
                                  setPluginConfigModalOpen(true)
                                }}
                                title="配置 API Key"
                              />
                            )}
                            <Button type="text" danger icon={<DeleteOutlined />} onClick={() => setSelectedPlugins(prev => prev.filter(id => id !== item.id))} />
                          </Space>
                        </List.Item>
                      )
                    }}
                  />
                </Panel>

                {/* 工作流组件 */}
                <Panel header="工作流组件" key="workflow" extra={
                  <Button type="link" size="small" icon={<PlusOutlined />} onClick={(e) => { e.stopPropagation(); message.info('请从下拉列表选择工作流') }}>添加</Button>
                }>
                  <Select
                    style={{ width: '100%' }}
                    mode="multiple"
                    placeholder="选择要绑定的工作流"
                    value={selectedWorkflows}
                    onChange={setSelectedWorkflows}
                    options={workflows.map(wf => ({
                      label: (
                        <Space>
                          <ShareAltOutlined />
                          {wf.name}
                          <Tag color={wf.status === 'published' ? 'green' : 'default'} style={{ marginLeft: 8 }}>
                            {wf.status === 'published' ? '已发布' : '草稿'}
                          </Tag>
                        </Space>
                      ),
                      value: wf.id,
                    }))}
                  />
                  <p className={styles.sectionHint}>工作流支持通过可视化的方式编排业务流程</p>
                </Panel>

                {/* 知识库 */}
                <Panel header="知识库" key="knowledge" extra={
                  <Button type="link" size="small" icon={<PlusOutlined />} onClick={(e) => { e.stopPropagation(); setKnowledgeModalOpen(true) }}>添加</Button>
                }>
                  <List
                    dataSource={knowledgeBases.filter(kb => selectedKnowledgeBases.includes(kb.id))}
                    locale={{ emptyText: '暂无知识库' }}
                    renderItem={item => (
                      <List.Item className={styles.abilityItem}>
                        <div className={styles.abilityInfo}>
                          <DatabaseFilled className={styles.abilityIcon} />
                          <div>
                            <div className={styles.abilityName}>{item.name}</div>
                            <div className={styles.abilityDesc}>{item.documentCount || 0} 个文档</div>
                          </div>
                        </div>
                        <Button type="text" danger icon={<DeleteOutlined />} onClick={() => setSelectedKnowledgeBases(prev => prev.filter(id => id !== item.id))} />
                      </List.Item>
                    )}
                  />
                  <p className={styles.sectionHint}>引用文本类型的数据作为上下文，最多支持关联5个知识库</p>
                </Panel>

                {/* 长期记忆 */}
                <Panel header="长期记忆" key="memory" extra={
                  <Switch checked={longTermMemory} onChange={setLongTermMemory} checkedChildren="开启" unCheckedChildren="关闭" />
                }>
                  <p className={styles.sectionHint}>总结聊天对话的内容，并用于更好的响应用户的消息。</p>
                </Panel>

                {/* 对话开场白 */}
                <Panel header="对话开场白" key="opening">
                  <Form.Item label="开场白文案">
                    <TextArea
                      rows={3}
                      value={openingMessage}
                      onChange={(e) => setOpeningMessage(e.target.value)}
                      placeholder="在此处填写 AI 应用的开场白"
                    />
                  </Form.Item>
                  <Form.Item label="开场白预设问题">
                    <div className={styles.questionList}>
                      {openingQuestions.map((q, index) => (
                        <Tag key={index} closable onClose={() => handleRemoveQuestion(index)} className={styles.questionTag}>
                          {q}
                        </Tag>
                      ))}
                    </div>
                    <Input
                      placeholder="输入开场白引导问题"
                      value={newQuestion}
                      onChange={(e) => setNewQuestion(e.target.value)}
                      onPressEnter={handleAddQuestion}
                      suffix={
                        <Button type="link" size="small" onClick={handleAddQuestion}>
                          <PlusOutlined />
                        </Button>
                      }
                    />
                  </Form.Item>
                </Panel>

                {/* 用户问题建议 */}
                <Panel header="用户问题建议" key="suggestion" extra={
                  <Switch checked={questionSuggestion} onChange={setQuestionSuggestion} checkedChildren="开启" unCheckedChildren="关闭" />
                }>
                  <p className={styles.sectionHint}>在回应后，自动根据对话内容提供3条用户提问建议。</p>
                </Panel>

                {/* 语音输入 */}
                <Panel header="语音输入" key="voiceInput" extra={
                  <Switch checked={voiceInput} onChange={setVoiceInput} checkedChildren="开启" unCheckedChildren="关闭" />
                }>
                  <p className={styles.sectionHint}>启用后，您可以使用语音输入。</p>
                </Panel>

                {/* 语音输出 */}
                <Panel header="语音输出" key="voiceOutput" extra={
                  <Switch checked={voiceOutput} onChange={setVoiceOutput} checkedChildren="开启" unCheckedChildren="关闭" />
                }>
                  <p className={styles.sectionHint}>启用后，AI回复将转换为语音输出。</p>
                </Panel>

                {/* 内容审查 */}
                <Panel header="内容审查" key="contentReview" extra={
                  <Switch checked={contentReviewEnabled} onChange={setContentReviewEnabled} checkedChildren="开启" unCheckedChildren="关闭" />
                }>
                  <p className={styles.sectionHint}>对用户输入以及大语言模型输出进行内容审查</p>
                  
                  {contentReviewEnabled && (
                    <div style={{ marginTop: 12 }}>
                      {/* 用户输入审查 */}
                      <div style={{ marginBottom: 12 }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
                          <span>用户输入审查</span>
                          <Switch size="small" checked={inputReviewEnabled} onChange={setInputReviewEnabled} />
                        </div>
                      </div>
                      
                      {/* AI输出审查 */}
                      <div style={{ marginBottom: 12 }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
                          <span>AI输出审查</span>
                          <Switch size="small" checked={outputReviewEnabled} onChange={setOutputReviewEnabled} />
                        </div>
                      </div>
                      
                      {/* 敏感词配置 */}
                      <div style={{ marginBottom: 12 }}>
                        <div style={{ marginBottom: 8, fontWeight: 500 }}>敏感词库</div>
                        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 4, marginBottom: 8 }}>
                          {sensitiveWords.map((word, index) => (
                            <Tag 
                              key={index} 
                              closable 
                              onClose={() => setSensitiveWords(prev => prev.filter((_, i) => i !== index))}
                            >
                              {word}
                            </Tag>
                          ))}
                        </div>
                        <div style={{ display: 'flex', gap: 8 }}>
                          <Input 
                            placeholder="添加敏感词" 
                            value={newSensitiveWord} 
                            onChange={(e) => setNewSensitiveWord(e.target.value)}
                            onPressEnter={() => {
                              if (newSensitiveWord.trim()) {
                                setSensitiveWords(prev => [...prev, newSensitiveWord.trim()])
                                setNewSensitiveWord('')
                              }
                            }}
                            style={{ flex: 1 }}
                          />
                          <Button onClick={() => {
                            if (newSensitiveWord.trim()) {
                              setSensitiveWords(prev => [...prev, newSensitiveWord.trim()])
                              setNewSensitiveWord('')
                            }
                          }}>添加</Button>
                        </div>
                      </div>
                      
                      {/* 处理动作 */}
                      <div>
                        <div style={{ marginBottom: 8, fontWeight: 500 }}>处理动作</div>
                        <Select 
                          value={reviewAction} 
                          onChange={setReviewAction}
                          style={{ width: '100%' }}
                        >
                          <Option value="block">拦截并提示</Option>
                          <Option value="replace">替换敏感词为 ***</Option>
                          <Option value="warn">记录告警并放行</Option>
                        </Select>
                      </div>
                    </div>
                  )}
                </Panel>
              </Collapse>
            </Card>
          </div>

          {/* 右侧预览与调试区 */}
          <div className={styles.previewPanel}>
            <Card className={styles.previewCard}>
              <div className={styles.cardHeader}>
                <span className={styles.cardTitle}>预览与调试</span>
                <Button type="link" icon={<HistoryOutlined />} onClick={() => setMemoryModalOpen(true)}>长期记忆</Button>
              </div>
              
              {/* 模型配置按钮 */}
              <div className={styles.modelBar}>
                <Button onClick={() => setModelModalOpen(true)}>
                  <RobotOutlined /> {getModelDisplayName()}
                </Button>
                <Button onClick={handleClearChat}>清空对话</Button>
              </div>

              {/* 对话区域 */}
              <div className={styles.chatContainer}>
                {chatMessages.length === 0 ? (
                  <div className={styles.chatEmpty}>
                    <RobotOutlined className={styles.chatEmptyIcon} />
                    <p>开始对话测试</p>
                    {openingMessage && (
                      <div className={styles.openingMessage}>
                        <Avatar icon={<RobotOutlined />} className={styles.assistantAvatar} />
                        <div className={styles.openingContent}>{openingMessage}</div>
                      </div>
                    )}
                  </div>
                ) : (
                  <div className={styles.chatMessages}>
                    {chatMessages.map((msg) => (
                      <div key={msg.id} className={`${styles.messageRow} ${msg.role === 'user' ? styles.userRow : styles.assistantRow}`}>
                        {msg.role === 'assistant' && (
                          <Avatar icon={<RobotOutlined />} className={styles.assistantAvatar} />
                        )}
                        <div className={`${styles.messageBubble} ${msg.role === 'user' ? styles.userBubble : styles.assistantBubble}`}>
                          <div className={styles.messageContent}>
                            {msg.content.split('\n').map((line, idx) => (
                              <React.Fragment key={idx}>
                                {line}
                                {idx < msg.content.split('\n').length - 1 && <br />}
                              </React.Fragment>
                            ))}
                          </div>
                          <div className={styles.messageMeta}>
                            <span>{msg.time}</span>
                            {msg.tokens && <span> · {msg.tokens} Tokens</span>}
                            <Button type="text" size="small" icon={<CopyOutlined />} onClick={() => {
                              navigator.clipboard.writeText(msg.content)
                              message.success('已复制')
                            }} />
                            <Button type="text" size="small" icon={<DeleteOutlined />} />
                          </div>
                        </div>
                        {msg.role === 'user' && (
                          <Avatar icon={<UserOutlined />} className={styles.userAvatar} />
                        )}
                      </div>
                    ))}
                    {chatLoading && (
                      <div className={`${styles.messageRow} ${styles.assistantRow}`}>
                        <Avatar icon={<RobotOutlined />} className={styles.assistantAvatar} />
                        <div className={`${styles.messageBubble} ${styles.assistantBubble}`}>
                          <Spin size="small" />
                        </div>
                      </div>
                    )}
                    
                    {/* 建议问题 */}
                    {!chatLoading && suggestedQuestions.length > 0 && (
                      <div className={styles.suggestedQuestions}>
                        {loadingSuggestions ? (
                          <Spin size="small" />
                        ) : (
                          suggestedQuestions.map((question, index) => (
                            <Button
                              key={index}
                              type="dashed"
                              size="small"
                              className={styles.suggestedQuestion}
                              onClick={() => handleSuggestionClick(question)}
                            >
                              {question}
                            </Button>
                          ))
                        )}
                      </div>
                    )}
                    <div ref={chatEndRef} />
                  </div>
                )}
                
                {/* 输入区域 - 放在 chatContainer 内部 */}
                <div className={styles.chatInput}>
                  <Button type="text" icon={voiceInput ? <AudioOutlined /> : <AudioMutedOutlined />} disabled={!voiceInput} />
                  <Input
                    placeholder="输入消息..."
                    value={inputMessage}
                    onChange={(e) => setInputMessage(e.target.value)}
                    onPressEnter={handleSendMessage}
                  />
                  <Button type="text" icon={<FileTextOutlined />} />
                  <Button type="primary" icon={<SendOutlined />} onClick={handleSendMessage} loading={chatLoading} />
                </div>
                
                {/* AI免责声明 */}
                <div className={styles.disclaimer}>
                  内容由AI生成，无法确保真实准确，仅供参考。
                </div>
              </div>
            </Card>
          </div>
          </>
        )}
      </div>

      {/* 模型配置弹窗 */}
      <Modal
        title="模型设置"
        open={modelModalOpen}
        onCancel={() => setModelModalOpen(false)}
        footer={[
          <Button key="cancel" onClick={() => setModelModalOpen(false)}>取消</Button>,
          <Button key="save" type="primary" onClick={() => { handleSave(); setModelModalOpen(false); }}>保存</Button>,
        ]}
        width={600}
      >
        <Form layout="vertical">
          <Form.Item label="模型">
            <Select value={modelConfig.model} onChange={(v) => setModelConfig(prev => ({ ...prev, model: v }))}>
              <Option value="qwen-turbo">通义千问 Turbo</Option>
              <Option value="qwen-plus">通义千问 Plus</Option>
              <Option value="qwen-max">通义千问 Max</Option>
              <Option value="gpt-3.5-turbo">GPT-3.5 Turbo</Option>
              <Option value="gpt-4">GPT-4</Option>
              <Option value="gpt-4o">GPT-4o</Option>
            </Select>
          </Form.Item>
          
          <Form.Item label={<span>温度 <Tooltip title="控制输出的随机性，值越高越有创意"><SettingOutlined /></Tooltip></span>}>
            <Row gutter={16}>
              <Col span={20}>
                <Slider min={0} max={2} step={0.1} value={modelConfig.temperature} onChange={(v) => setModelConfig(prev => ({ ...prev, temperature: v }))} />
              </Col>
              <Col span={4}>
                <InputNumber min={0} max={2} step={0.1} value={modelConfig.temperature} onChange={(v) => setModelConfig(prev => ({ ...prev, temperature: v ?? 0.7 }))} style={{ width: '100%' }} />
              </Col>
            </Row>
          </Form.Item>
          
          <Form.Item label={<span>Top P <Tooltip title="核采样参数"><SettingOutlined /></Tooltip></span>}>
            <Row gutter={16}>
              <Col span={20}>
                <Slider min={0} max={1} step={0.1} value={modelConfig.topP} onChange={(v) => setModelConfig(prev => ({ ...prev, topP: v }))} />
              </Col>
              <Col span={4}>
                <InputNumber min={0} max={1} step={0.1} value={modelConfig.topP} onChange={(v) => setModelConfig(prev => ({ ...prev, topP: v ?? 0.9 }))} style={{ width: '100%' }} />
              </Col>
            </Row>
          </Form.Item>
          
          <Form.Item label={<span>存在惩罚 <Tooltip title="惩罚已出现过的token，鼓励新内容"><SettingOutlined /></Tooltip></span>}>
            <Row gutter={16}>
              <Col span={20}>
                <Slider min={-2} max={2} step={0.1} value={modelConfig.presencePenalty} onChange={(v) => setModelConfig(prev => ({ ...prev, presencePenalty: v }))} />
              </Col>
              <Col span={4}>
                <InputNumber min={-2} max={2} step={0.1} value={modelConfig.presencePenalty} onChange={(v) => setModelConfig(prev => ({ ...prev, presencePenalty: v ?? 0 }))} style={{ width: '100%' }} />
              </Col>
            </Row>
          </Form.Item>
          
          <Form.Item label={<span>频率惩罚 <Tooltip title="惩罚高频token，抑制重复"><SettingOutlined /></Tooltip></span>}>
            <Row gutter={16}>
              <Col span={20}>
                <Slider min={-2} max={2} step={0.1} value={modelConfig.frequencyPenalty} onChange={(v) => setModelConfig(prev => ({ ...prev, frequencyPenalty: v }))} />
              </Col>
              <Col span={4}>
                <InputNumber min={-2} max={2} step={0.1} value={modelConfig.frequencyPenalty} onChange={(v) => setModelConfig(prev => ({ ...prev, frequencyPenalty: v ?? 0 }))} style={{ width: '100%' }} />
              </Col>
            </Row>
          </Form.Item>
          
          <Form.Item label="携带上文轮数">
            <InputNumber min={1} max={50} value={modelConfig.contextWindow} onChange={(v) => setModelConfig(prev => ({ ...prev, contextWindow: v ?? 10 }))} style={{ width: '100%' }} />
          </Form.Item>
          
          <Form.Item label="最大回复长度">
            <InputNumber min={256} max={8192} step={256} value={modelConfig.maxTokens} onChange={(v) => setModelConfig(prev => ({ ...prev, maxTokens: v ?? 2048 }))} style={{ width: '100%' }} />
          </Form.Item>
        </Form>
      </Modal>

      {/* 知识库选择弹窗 */}
      <Modal
        title="添加知识库"
        open={knowledgeModalOpen}
        onCancel={() => setKnowledgeModalOpen(false)}
        onOk={() => setKnowledgeModalOpen(false)}
        width={600}
      >
        <List
          dataSource={knowledgeBases}
          renderItem={item => (
            <List.Item
              actions={[
                <Switch
                  checked={selectedKnowledgeBases.includes(item.id)}
                  onChange={(checked) => {
                    if (checked) {
                      if (selectedKnowledgeBases.length >= 5) {
                        message.warning('最多只能关联5个知识库')
                        return
                      }
                      setSelectedKnowledgeBases(prev => [...prev, item.id])
                    } else {
                      setSelectedKnowledgeBases(prev => prev.filter(id => id !== item.id))
                    }
                  }}
                />
              ]}
            >
              <List.Item.Meta
                avatar={<DatabaseFilled style={{ fontSize: 24, color: '#1677ff' }} />}
                title={item.name}
                description={`${item.documentCount || 0} 个文档`}
              />
            </List.Item>
          )}
        />
      </Modal>

      {/* 插件选择弹窗 */}
      <Modal
        title="添加插件"
        open={pluginModalOpen}
        onCancel={() => setPluginModalOpen(false)}
        onOk={() => setPluginModalOpen(false)}
        width={600}
      >
        {plugins.length === 0 ? (
          <div style={{ textAlign: 'center', padding: '40px 0', color: '#999' }}>
            <p>暂无已安装的插件</p>
            <p>请先前往插件广场安装插件</p>
          </div>
        ) : (
          <List
            dataSource={plugins}
            renderItem={item => {
              const installed = installedPlugins.find((i: any) => i.pluginId === item.id)
              const hasApiKey = installed?.apiKeyMask
              
              return (
                <List.Item
                  actions={[
                    <Switch
                      checked={selectedPlugins.includes(item.id)}
                      onChange={(checked) => {
                        if (checked) {
                          setSelectedPlugins(prev => [...prev, item.id])
                        } else {
                          setSelectedPlugins(prev => prev.filter(id => id !== item.id))
                        }
                      }}
                    />
                  ]}
                >
                  <List.Item.Meta
                    avatar={<ToolOutlined style={{ fontSize: 24, color: '#722ed1' }} />}
                    title={
                      <span>
                        {item.name}
                        {hasApiKey && <Tag color="success" style={{ marginLeft: 8 }}>已配置API Key</Tag>}
                      </span>
                    }
                    description={item.description}
                  />
                </List.Item>
              )
            }}
          />
        )}
      </Modal>
      
      {/* 长期记忆管理弹窗 */}
      <MemoryManager
        open={memoryModalOpen}
        appId={id || ''}
        onClose={() => setMemoryModalOpen(false)}
      />
      
      {/* 发布历史弹窗 */}
      <Modal
        title="发布历史"
        open={publishHistoryOpen}
        onCancel={() => setPublishHistoryOpen(false)}
        footer={null}
        width={480}
      >
        <Spin spinning={publishHistoryLoading}>
          <div style={{ marginBottom: 12 }}>
            <span style={{ color: '#8c8c8c' }}>共计 {publishHistory.length} 条发布记录</span>
          </div>
          <List
            dataSource={publishHistory}
            locale={{ emptyText: '暂无发布记录' }}
            renderItem={(item: any) => (
              <List.Item>
                <div style={{ width: '100%', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  <div>
                    <div style={{ fontWeight: 500 }}>版本 #{String(item.versionNumber).padStart(3, '0')}</div>
                    <div style={{ fontSize: 12, color: '#8c8c8c', marginTop: 4 }}>
                      发布时间: {item.publishedAt ? new Date(item.publishedAt).toLocaleString() : '-'}
                    </div>
                    <div style={{ fontSize: 12, color: '#8c8c8c' }}>
                      发布者: {item.publishedByName || '未知'}
                    </div>
                  </div>
                  {app?.status === 'published' && publishHistory[0]?.id === item.id && (
                    <Tag color="green">当前版本</Tag>
                  )}
                </div>
              </List.Item>
            )}
          />
        </Spin>
      </Modal>
      
      {/* 发布抽屉 */}
      <Drawer
        title="发布"
        placement="right"
        width={400}
        open={publishDrawerOpen}
        onClose={() => setPublishDrawerOpen(false)}
        footer={null}
      >
        <div style={{ padding: '20px 0' }}>
          {/* 最新发布信息 */}
          {publishHistory.length > 0 && (
            <div style={{ 
              display: 'flex', 
              justifyContent: 'space-between', 
              alignItems: 'center',
              marginBottom: 24 
            }}>
              <div>
                <div style={{ fontWeight: 500, marginBottom: 4 }}>最新发布</div>
                <div style={{ fontSize: 13, color: '#8c8c8c' }}>
                  发布于 {formatRelativeTime(publishHistory[0]?.publishedAt)}
                </div>
              </div>
              {publishHistory.length > 1 && (
                <Button onClick={handleRestore}>恢复</Button>
              )}
            </div>
          )}
          
          {/* 发布按钮 */}
          <Button 
            type="primary" 
            block 
            size="large"
            onClick={handlePublishUpdate}
            loading={saving}
          >
            发布更新
          </Button>
          
          <div style={{ 
            marginTop: 16, 
            textAlign: 'center', 
            fontSize: 13, 
            color: '#8c8c8c' 
          }}>
            发布后将在应用广场展示
          </div>
        </div>
      </Drawer>
      
      {/* 微信公众号配置弹窗 */}
      <Modal
        title="微信公众号配置"
        open={wechatModalOpen}
        onCancel={() => setWechatModalOpen(false)}
        onOk={handleSaveWechatConfig}
        okText="保存"
        cancelText="取消"
        width={600}
      >
        <Form layout="vertical">
          <Form.Item label="服务器IP" required>
            <Input 
              placeholder="请输入服务器公网IP" 
              value={wechatConfig.serverIp || ''}
              onChange={(e) => setWechatConfig({ ...wechatConfig, serverIp: e.target.value })}
            />
          </Form.Item>
          <Form.Item label="服务器地址(URL)" required>
            <Input 
              value={(publishChannels.find(c => c.channelType === 'wechat')?.config as any)?.serverUrl || '配置保存后自动生成'}
              disabled
            />
          </Form.Item>
          <Form.Item label="开发者ID(AppID)" required>
            <Input 
              placeholder="请输入微信公众号AppID"
              value={wechatConfig.appId}
              onChange={(e) => setWechatConfig({ ...wechatConfig, appId: e.target.value })}
            />
          </Form.Item>
          <Form.Item label="开发者密码(AppSecret)" required>
            <Input.Password 
              placeholder="请输入微信公众号AppSecret"
              value={wechatConfig.appSecret}
              onChange={(e) => setWechatConfig({ ...wechatConfig, appSecret: e.target.value })}
            />
          </Form.Item>
          <Form.Item label="令牌(Token)" required>
            <Input 
              placeholder="请输入Token（需与公众号后台一致）"
              value={wechatConfig.token}
              onChange={(e) => setWechatConfig({ ...wechatConfig, token: e.target.value })}
            />
          </Form.Item>
        </Form>
      </Modal>
      
      {/* 飞书配置弹窗 */}
      <Modal
        title="飞书Bot配置"
        open={feishuModalOpen}
        onCancel={() => {
          setFeishuModalOpen(false)
          setFeishuConfig({ appId: '', appSecret: '' })
        }}
        onOk={handleSaveFeishuConfig}
        okText="保存"
        cancelText="取消"
        width={700}
      >
        <Alert
          message="配置步骤"
          description={
            <ol style={{ margin: 0, paddingLeft: 20 }}>
              <li>在飞书开放平台创建企业自建应用</li>
              <li>在应用详情页获取 App ID 和 App Secret</li>
              <li>在「事件订阅」中配置请求网址（保存后下方会显示）</li>
              <li>添加事件：im.message.receive_v1（接收消息）</li>
              <li>发布应用并添加到群聊或启用机器人</li>
            </ol>
          }
          type="info"
          showIcon
          style={{ marginBottom: 24 }}
        />
        <Form layout="vertical">
          <Form.Item label="App ID" required>
            <Input 
              placeholder="请输入飞书应用App ID"
              value={feishuConfig.appId}
              onChange={(e) => setFeishuConfig({ ...feishuConfig, appId: e.target.value })}
            />
          </Form.Item>
          <Form.Item label="App Secret" required>
            <Input.Password 
              placeholder="请输入飞书应用App Secret"
              value={feishuConfig.appSecret}
              onChange={(e) => setFeishuConfig({ ...feishuConfig, appSecret: e.target.value })}
            />
          </Form.Item>
          {(() => {
            const feishuChannel = publishChannels.find(c => c.channelType === 'feishu')
            const config = feishuChannel?.config as FeishuConfig
            if (config?.eventUrlPath) {
              // 飞书事件回调不走 /api/v1 前缀，直接使用网关地址
              // 生产环境需要配置 VITE_GATEWAY_URL 环境变量
              const gatewayUrl = import.meta.env.VITE_GATEWAY_URL || 'http://localhost:8080'
              const eventUrl = gatewayUrl + config.eventUrlPath
              return (
                <Form.Item label="事件回调 URL（复制到飞书开放平台的事件订阅）">
                  <Input.Group compact>
                    <Input 
                      style={{ width: 'calc(100% - 80px)' }}
                      value={eventUrl}
                      readOnly
                    />
                    <Button 
                      onClick={() => {
                        navigator.clipboard.writeText(eventUrl)
                        message.success('已复制到剪贴板')
                      }}
                    >
                      复制
                    </Button>
                  </Input.Group>
                </Form.Item>
              )
            }
            return null
          })()}
        </Form>
      </Modal>

      {/* 插件 API Key 配置弹窗 */}
      <Modal
        title={`配置 ${currentPluginForConfig?.name || '插件'} API Key`}
        open={pluginConfigModalOpen}
        onCancel={() => {
          setPluginConfigModalOpen(false)
          setCurrentPluginForConfig(null)
          setPluginApiKey('')
        }}
        onOk={async () => {
          if (!currentPluginForConfig || !id) return
          
          setPluginConfigLoading(true)
          try {
            const { workspaceId } = useAuthStore.getState()
            const wsId = workspaceId || user?.id || ''
            await pluginApi.configurePlugin(
              currentPluginForConfig.id,
              wsId,
              { apiKey: pluginApiKey }
            )
            message.success('API Key 配置成功')
            setPluginConfigModalOpen(false)
            setCurrentPluginForConfig(null)
            setPluginApiKey('')
          } catch (error: any) {
            message.error('配置失败: ' + (error.message || '未知错误'))
          } finally {
            setPluginConfigLoading(false)
          }
        }}
        okText="保存"
        cancelText="取消"
        confirmLoading={pluginConfigLoading}
        width={500}
      >
        <Form layout="vertical">
          <Form.Item 
            label="API Key" 
            required
            extra="请输入该插件服务提供商的 API Key，用于调用第三方服务"
          >
            <Input.Password
              placeholder="请输入 API Key"
              value={pluginApiKey}
              onChange={(e) => setPluginApiKey(e.target.value)}
            />
          </Form.Item>
          {currentPluginForConfig?.provider && (
            <Form.Item>
              <div style={{ fontSize: 12, color: '#8c8c8c' }}>
                服务提供商: {currentPluginForConfig.provider}
              </div>
            </Form.Item>
          )}
        </Form>
      </Modal>
    </div>
  )
}

// 数字输入组件
const InputNumber: React.FC<{
  value: number
  onChange: (value: number | null) => void
  min?: number
  max?: number
  step?: number
  style?: React.CSSProperties
}> = ({ value, onChange, min, max, step, style }) => {
  return (
    <Input
      type="number"
      value={value}
      onChange={(e) => onChange(parseFloat(e.target.value))}
      min={min}
      max={max}
      step={step}
      style={style}
    />
  )
}

export default AppDetail
