import React, { useState, useEffect, useRef } from 'react'
import { useParams } from 'react-router-dom'
import {
  Layout,
  Input,
  Button,
  List,
  Avatar,
  Typography,
  Empty,
  Spin,
  Dropdown,
  Modal,
  Form,
  message,
  Badge,
  Tooltip,
  Select,
} from 'antd'
import {
  SendOutlined,
  PlusOutlined,
  DeleteOutlined,
  PushpinOutlined,
  PushpinFilled,
  MoreOutlined,
  RobotOutlined,
  UserOutlined,
  StopOutlined,
  ReloadOutlined,
  LikeOutlined,
  DislikeOutlined,
  SettingOutlined,
} from '@ant-design/icons'
import ReactMarkdown from 'react-markdown'
import type { Conversation, ChatMessage } from '@/types'
import { conversationApi } from '@/services/conversationApi'
import { appApi } from '@/services/appApi'
import { listEnabledConfigs } from '@/services/llmConfigApi'
import styles from './Chat.module.css'

const { Header, Sider, Content } = Layout
const { TextArea } = Input
const { Text, Title } = Typography
const { Option } = Select

const Chat: React.FC = () => {
  const { appId } = useParams<{ appId: string }>()
  const [conversations, setConversations] = useState<Conversation[]>([])
  const [currentConversation, setCurrentConversation] = useState<Conversation | null>(null)
  const [messages, setMessages] = useState<ChatMessage[]>([])
  const [inputValue, setInputValue] = useState('')
  const [loading, setLoading] = useState(false)
  const [sending, setSending] = useState(false)
  const [isNewModalOpen, setIsNewModalOpen] = useState(false)
  const [form] = Form.useForm()
  const messagesEndRef = useRef<HTMLDivElement>(null)

  // 多模型选择 - 从 API 动态加载
  const [availableModels, setAvailableModels] = useState<Array<{ value: string; label: string; provider: string }>>([])
  const [selectedModel, setSelectedModel] = useState('qwen-max')
  const [appConfig, setAppConfig] = useState<any>(null)

  // 加载可用模型列表
  useEffect(() => {
    const fetchModels = async () => {
      try {
        const configs = await listEnabledConfigs()
        const models = (configs || []).map(config => ({
          value: config.defaultModel || config.provider,
          label: config.name || `${config.providerName} · ${config.defaultModel}`,
          provider: config.provider,
        }))
        setAvailableModels(models)
      } catch (error) {
        console.error('加载模型列表失败:', error)
        setAvailableModels([])
      }
    }
    fetchModels()
  }, [])

  // 加载会话列表
  useEffect(() => {
    if (appId) {
      fetchConversations()
      fetchAppConfig()
    }
  }, [appId])

  // 加载应用配置
  const fetchAppConfig = async () => {
    if (!appId) return
    try {
      const app = await appApi.getApp(appId)
      setAppConfig(app)
      // 设置默认模型
      if (app.modelConfig?.model) {
        setSelectedModel(app.modelConfig.model)
      }
    } catch (error) {
      console.error('获取应用配置失败:', error)
    }
  }

  // 加载当前会话的消息
  useEffect(() => {
    if (currentConversation) {
      fetchMessages(currentConversation.id)
    }
  }, [currentConversation])

  // 滚动到底部
  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages])

  const fetchConversations = async () => {
    if (!appId) return
    setLoading(true)
    try {
      const response = await conversationApi.getConversations(appId)
      setConversations(response.content)
      if (response.content.length > 0 && !currentConversation) {
        setCurrentConversation(response.content[0])
      }
    } catch (error) {
      message.error('获取会话列表失败')
    } finally {
      setLoading(false)
    }
  }

  const fetchMessages = async (conversationId: string) => {
    try {
      const response = await conversationApi.getMessages(conversationId)
      setMessages(response.content)
    } catch (error) {
      message.error('获取消息失败')
    }
  }

  const handleCreateConversation = async (values: { title: string }) => {
    if (!appId) return
    try {
      const response = await conversationApi.createConversation(appId, values.title)
      setConversations([response, ...conversations])
      setCurrentConversation(response)
      setIsNewModalOpen(false)
      form.resetFields()
      message.success('会话创建成功')
    } catch (error) {
      message.error('创建会话失败')
    }
  }

  const handleDeleteConversation = async (conversation: Conversation) => {
    Modal.confirm({
      title: '确认删除',
      content: `确定要删除会话 "${conversation.title}" 吗？`,
      okText: '删除',
      okType: 'danger',
      onOk: async () => {
        try {
          await conversationApi.deleteConversation(conversation.id)
          setConversations(conversations.filter((c) => c.id !== conversation.id))
          if (currentConversation?.id === conversation.id) {
            setCurrentConversation(null)
            setMessages([])
          }
          message.success('会话已删除')
        } catch (error) {
          message.error('删除失败')
        }
      },
    })
  }

  const handlePinConversation = async (conversation: Conversation) => {
    try {
      await conversationApi.pinConversation(conversation.id, !conversation.isPinned)
      setConversations(
        conversations.map((c) =>
          c.id === conversation.id ? { ...c, isPinned: !c.isPinned } : c
        )
      )
      message.success(conversation.isPinned ? '已取消置顶' : '已置顶')
    } catch (error) {
      message.error('操作失败')
    }
  }

  const handleSendMessage = async () => {
    if (!inputValue.trim() || !currentConversation) return

    const userMessage: ChatMessage = {
      id: Date.now().toString(),
      role: 'user',
      content: inputValue,
      timestamp: new Date().toISOString(),
    }

    setMessages([...messages, userMessage])
    setInputValue('')
    setSending(true)

    try {
      // 模拟流式响应
      const response = await conversationApi.sendMessage(currentConversation.id, userMessage.content)
      setMessages((prev) => [...prev, response])
    } catch (error) {
      // 模拟AI回复
      const aiMessage: ChatMessage = {
        id: (Date.now() + 1).toString(),
        role: 'assistant',
        content: `这是AI对 "${userMessage.content}" 的回复。\n\n在实际应用中，这里会显示真实的AI响应内容。`,
        timestamp: new Date().toISOString(),
      }
      setMessages((prev) => [...prev, aiMessage])
    } finally {
      setSending(false)
    }
  }

  const handleRegenerate = async (messageId: string) => {
    try {
      const response = await conversationApi.regenerateMessage(messageId)
      // 更新最后一条AI消息
      setMessages((prev) =>
        prev.map((m, index) =>
          index === prev.length - 1 ? response : m
        )
      )
    } catch (error) {
      message.error('重新生成失败')
    }
  }

  const handleFeedback = async (messageId: string, feedback: 'like' | 'dislike') => {
    try {
      await conversationApi.feedbackMessage(messageId, feedback)
      message.success('反馈已提交')
    } catch (error) {
      message.error('反馈提交失败')
    }
  }

  const getConversationMenu = (conversation: Conversation) => ({
    items: [
      {
        key: 'pin',
        icon: conversation.isPinned ? <PushpinFilled /> : <PushpinOutlined />,
        label: conversation.isPinned ? '取消置顶' : '置顶',
        onClick: () => handlePinConversation(conversation),
      },
      {
        type: 'divider' as const,
      },
      {
        key: 'delete',
        icon: <DeleteOutlined />,
        label: '删除',
        danger: true,
        onClick: () => handleDeleteConversation(conversation),
      },
    ],
  })

  const formatTime = (timestamp: string) => {
    const date = new Date(timestamp)
    return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  }

  return (
    <Layout className={styles.container}>
      {/* 左侧会话列表 */}
      <Sider width={280} className={styles.sider} theme="light">
        <div className={styles.siderHeader}>
          <Button
            type="primary"
            icon={<PlusOutlined />}
            block
            onClick={() => setIsNewModalOpen(true)}
          >
            新建会话
          </Button>
        </div>

        <div className={styles.conversationList}>
          <Spin spinning={loading}>
            {conversations.length > 0 ? (
              conversations
                .sort((a, b) => (b.isPinned ? 1 : 0) - (a.isPinned ? 1 : 0))
                .map((conversation) => (
                  <div
                    key={conversation.id}
                    className={`${styles.conversationItem} ${
                      currentConversation?.id === conversation.id ? styles.active : ''
                    }`}
                    onClick={() => setCurrentConversation(conversation)}
                  >
                    <div className={styles.conversationInfo}>
                      <Text className={styles.conversationTitle} ellipsis>
                        {conversation.isPinned && <PushpinFilled className={styles.pinIcon} />}
                        {conversation.title}
                      </Text>
                      <Text className={styles.conversationTime} type="secondary">
                        {formatTime(conversation.updatedAt)}
                      </Text>
                    </div>
                    <Dropdown
                      menu={getConversationMenu(conversation)}
                      placement="bottomRight"
                    >
                      <Button type="text" size="small" icon={<MoreOutlined />} onClick={(e) => e.stopPropagation()} />
                    </Dropdown>
                  </div>
                ))
            ) : (
              <Empty description="暂无会话" className={styles.empty} />
            )}
          </Spin>
        </div>
      </Sider>

      {/* 右侧对话区域 */}
      <Layout className={styles.chatLayout}>
        {currentConversation ? (
          <>
            <Header className={styles.chatHeader}>
              <Title level={5} className={styles.chatTitle}>
                {currentConversation.title}
              </Title>
            </Header>

            <Content className={styles.chatContent}>
              <div className={styles.messages}>
                {messages.length === 0 ? (
                  <div className={styles.welcome}>
                    <Avatar size={64} icon={<RobotOutlined />} className={styles.welcomeAvatar} />
                    <Title level={4}>开始对话</Title>
                    <Text type="secondary">输入您的问题，AI助手将为您提供帮助</Text>
                  </div>
                ) : (
                  messages.map((message) => (
                    <div
                      key={message.id}
                      className={`${styles.message} ${
                        message.role === 'user' ? styles.userMessage : styles.aiMessage
                      }`}
                    >
                      <Avatar
                        icon={message.role === 'user' ? <UserOutlined /> : <RobotOutlined />}
                        className={message.role === 'user' ? styles.userAvatar : styles.aiAvatar}
                      />
                      <div className={styles.messageContent}>
                        <div className={styles.messageBubble}>
                          {message.role === 'assistant' ? (
                            <ReactMarkdown className={styles.markdown}>
                              {message.content}
                            </ReactMarkdown>
                          ) : (
                            <Text>{message.content}</Text>
                          )}
                        </div>
                        <div className={styles.messageFooter}>
                          <Text type="secondary" className={styles.messageTime}>
                            {formatTime(message.timestamp)}
                          </Text>
                          {message.role === 'assistant' && (
                            <div className={styles.messageActions}>
                              <Tooltip title="重新生成">
                                <Button
                                  type="text"
                                  size="small"
                                  icon={<ReloadOutlined />}
                                  onClick={() => handleRegenerate(message.id)}
                                />
                              </Tooltip>
                              <Tooltip title="点赞">
                                <Button
                                  type="text"
                                  size="small"
                                  icon={<LikeOutlined />}
                                  onClick={() => handleFeedback(message.id, 'like')}
                                />
                              </Tooltip>
                              <Tooltip title="点踩">
                                <Button
                                  type="text"
                                  size="small"
                                  icon={<DislikeOutlined />}
                                  onClick={() => handleFeedback(message.id, 'dislike')}
                                />
                              </Tooltip>
                            </div>
                          )}
                        </div>
                      </div>
                    </div>
                  ))
                )}
                {sending && (
                  <div className={`${styles.message} ${styles.aiMessage}`}>
                    <Avatar icon={<RobotOutlined />} className={styles.aiAvatar} />
                    <div className={styles.messageContent}>
                      <div className={styles.typing}>
                        <span></span>
                        <span></span>
                        <span></span>
                      </div>
                    </div>
                  </div>
                )}
                <div ref={messagesEndRef} />
              </div>
            </Content>

            <div className={styles.inputArea}>
              {/* 模型选择 */}
              <div className={styles.modelSelector}>
                <Text type="secondary" style={{ marginRight: 8 }}>模型:</Text>
                <Select
                  value={selectedModel}
                  onChange={setSelectedModel}
                  style={{ minWidth: 160 }}
                  size="small"
                >
                  {availableModels.map(model => (
                    <Option key={model.value} value={model.value}>
                      {model.label}
                    </Option>
                  ))}
                </Select>
              </div>
              
              <div className={styles.inputWrapper}>
                <TextArea
                  value={inputValue}
                  onChange={(e) => setInputValue(e.target.value)}
                  placeholder="输入您的问题..."
                  autoSize={{ minRows: 1, maxRows: 4 }}
                  className={styles.input}
                  onPressEnter={(e) => {
                    if (!e.shiftKey) {
                      e.preventDefault()
                      handleSendMessage()
                    }
                  }}
                />
                <Button
                  type="primary"
                  icon={<SendOutlined />}
                  className={styles.sendBtn}
                  loading={sending}
                  onClick={handleSendMessage}
                  disabled={!inputValue.trim()}
                />
              </div>
              <Text type="secondary" className={styles.inputHint}>
                按 Enter 发送，Shift + Enter 换行
              </Text>
            </div>
          </>
        ) : (
          <div className={styles.emptyChat}>
            <Empty description="选择一个会话或创建新会话开始对话">
              <Button type="primary" icon={<PlusOutlined />} onClick={() => setIsNewModalOpen(true)}>
                新建会话
              </Button>
            </Empty>
          </div>
        )}
      </Layout>

      {/* 新建会话弹窗 */}
      <Modal
        title="新建会话"
        open={isNewModalOpen}
        onCancel={() => {
          setIsNewModalOpen(false)
          form.resetFields()
        }}
        footer={null}
      >
        <Form form={form} layout="vertical" onFinish={handleCreateConversation}>
          <Form.Item
            name="title"
            label="会话标题"
            rules={[{ required: true, message: '请输入会话标题' }]}
          >
            <Input placeholder="例如：产品咨询" />
          </Form.Item>
          <Form.Item className={styles.modalFooter}>
            <Button onClick={() => setIsNewModalOpen(false)} style={{ marginRight: 8 }}>
              取消
            </Button>
            <Button type="primary" htmlType="submit">
              创建
            </Button>
          </Form.Item>
        </Form>
      </Modal>
    </Layout>
  )
}

export default Chat