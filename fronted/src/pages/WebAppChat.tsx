import React, { useEffect, useState, useRef } from 'react'
import { useParams } from 'react-router-dom'
import {message, Spin, Avatar, Button, Tooltip } from 'antd'
import {
  SendOutlined,
  RobotOutlined,
  UserOutlined,
  CopyOutlined,
  ReloadOutlined,
  LikeOutlined,
  DislikeOutlined,
  ShareAltOutlined,
  EditOutlined,
  PlusOutlined,
  ThunderboltOutlined,
  SearchOutlined,
  DeleteOutlined,
} from '@ant-design/icons'
import styles from './WebAppChat.module.css'

interface AppInfo {
  id: string
  name: string
  description?: string
  openingMessage?: string
  openingQuestions?: string[]
  systemPrompt?: string
  questionSuggestion?: boolean
}

interface ChatMessage {
  id: string
  role: 'user' | 'assistant'
  content: string
  time: string
  thinking?: string
}

interface ChatSession {
  id: string
  title: string
  messages: ChatMessage[]
  createdAt: Date
  conversationId?: string
}

const WebAppChat: React.FC = () => {
  const { token } = useParams<{ token: string }>()
  const [appInfo, setAppInfo] = useState<AppInfo | null>(null)
  const [loading, setLoading] = useState(true)
  const [sending, setSending] = useState(false)
  const [inputMessage, setInputMessage] = useState('')
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([])
  const [conversationId, setConversationId] = useState<string>('')
  const [suggestedQuestions, setSuggestedQuestions] = useState<string[]>([])
  const [loadingSuggestions, setLoadingSuggestions] = useState(false)
  const [sessions, setSessions] = useState<ChatSession[]>([])
  const [currentSessionId, setCurrentSessionId] = useState<string>('')
  const [showThinking, setShowThinking] = useState<Record<string, boolean>>({})
  const chatEndRef = useRef<HTMLDivElement>(null)

  // 获取或生成访客ID（用于隐私隔离）
  const getVisitorId = (): string => {
    const storageKey = 'zhiweiton-visitor-id'
    let visitorId = localStorage.getItem(storageKey)
    if (!visitorId) {
      // 生成访客ID：visitor-前缀 + 时间戳 + 随机字符串
      visitorId = `visitor-${Date.now()}-${Math.random().toString(36).substring(2, 11)}`
      localStorage.setItem(storageKey, visitorId)
      console.log('生成新访客ID:', visitorId)
    }
    return visitorId
  }

  const [visitorId] = useState<string>(() => getVisitorId())

  // 保存 conversationId 到 localStorage（仅用于刷新页面恢复当前会话）
  useEffect(() => {
    if (conversationId && token) {
      localStorage.setItem(`webapp-conversation-${token}`, conversationId)
    }
  }, [conversationId, token])

  // 初始化：获取应用信息并加载历史对话
  useEffect(() => {
    if (token) {
      initChat()
    }
  }, [token])

  // 初始化聊天
  const initChat = async () => {
    // 先获取应用信息（显示开场白）
    await fetchAppInfo()

    // 加载会话列表（左侧历史记录）
    await loadSessions()

    // 不自动恢复之前的对话，保持新对话状态
    // 清除之前的 conversationId，让用户点击历史记录时才加载
    setConversationId('')
    setCurrentSessionId('')
  }

  // 加载会话列表（按访客ID隔离）
  const loadSessions = async () => {
    try {
      const response = await fetch(`/api/v1/public/web-app/chat/sessions?token=${token}&visitorId=${encodeURIComponent(visitorId)}`)
      if (response.ok) {
        const data = await response.json()
        if (data.success && data.data) {
          const sessionsData = data.data.map((s: any) => ({
            id: s.id,
            title: s.title,
            conversationId: s.conversationId,
            createdAt: new Date(s.createdAt),
            messages: [] as ChatMessage[]
          }))
          setSessions(sessionsData)
          console.log('已加载会话列表:', sessionsData.length, '个会话')
        }
      } else {
        console.error('加载会话列表失败:', response.status)
      }
    } catch (error) {
      console.error('加载会话列表失败:', error)
    }
  }

  // 加载对话历史
  const loadChatHistory = async (convId: string) => {
    try {
      const response = await fetch(`/api/v1/public/web-app/chat/history?token=${token}&conversationId=${convId}`)
      if (response.ok) {
        const data = await response.json()
        if (data.success && data.data && data.data.length > 0) {
          // 转换历史消息格式
          const historyMessages: ChatMessage[] = data.data.map((msg: any, index: number) => ({
            id: `history-${index}`,
            role: msg.role,
            content: msg.content,
            time: new Date().toLocaleTimeString()
          }))
          setChatMessages(historyMessages)
          console.log('已加载历史对话:', historyMessages.length, '条消息')
        } else {
          console.log('没有历史对话或历史为空')
        }
      } else {
        console.error('加载历史对话失败:', response.status)
      }
    } catch (error) {
      console.error('加载历史对话失败:', error)
    }
  }

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [chatMessages])

  const fetchAppInfo = async () => {
    try {
      const response = await fetch(`/api/v1/public/web-app/${token}`)
      if (!response.ok) {
        throw new Error('应用不存在或已下线')
      }
      const data = await response.json()
      setAppInfo(data)

      // 设置开场白（只有在没有历史消息时才设置）
      if (data.openingMessage) {
        setChatMessages(prev => {
          // 如果已经有消息（历史对话），则不覆盖
          if (prev.length > 0) {
            return prev
          }
          return [{
            id: 'opening',
            role: 'assistant',
            content: data.openingMessage,
            time: new Date().toLocaleTimeString()
          }]
        })
      }
      
      // 设置开场问题
      if (data.openingQuestions && data.openingQuestions.length > 0) {
        setSuggestedQuestions(data.openingQuestions)
      }
    } catch (error: any) {
      message.error(error.message || '加载应用失败')
    } finally {
      setLoading(false)
    }
  }

  const handleSendMessage = async () => {
    if (!inputMessage.trim() || sending) return

    const userMessage = inputMessage.trim()
    setInputMessage('')
    
    // 添加用户消息
    const userMsg: ChatMessage = {
      id: Date.now().toString(),
      role: 'user',
      content: userMessage,
      time: new Date().toLocaleTimeString()
    }
    setChatMessages(prev => [...prev, userMsg])
    setSuggestedQuestions([])

    // 添加AI消息占位
    const aiMsgId = (Date.now() + 1).toString()
    setChatMessages(prev => [...prev, {
      id: aiMsgId,
      role: 'assistant',
      content: '',
      time: new Date().toLocaleTimeString()
    }])

    setSending(true)

    try {
      // 后端通过 conversationId 管理历史，前端只需发送当前消息
      const response = await fetch('/api/v1/public/web-app/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          token,
          message: userMessage,
          conversationId,
          visitorId,
        }),
      })

      if (!response.ok) {
        throw new Error('发送失败')
      }

      const reader = response.body?.getReader()
      const decoder = new TextDecoder()
      let aiContent = ''

      if (reader) {
        let buffer = ''
        
        // eslint-disable-next-line no-constant-condition
        while (true) {
          const { done, value } = await reader.read()
          if (done) break

          buffer += decoder.decode(value)
          
          const lines = buffer.split('\n')
          buffer = ''
          
          for (let i = 0; i < lines.length; i++) {
            const line = lines[i]
            
            if (i === lines.length - 1 && line && !line.endsWith('}')) {
              buffer = line
              continue
            }
            
            if (line.startsWith('data:')) {
              const data = line.slice(5).trim()
              if (data === '[DONE]') {
                continue
              }
              try {
                const parsed = JSON.parse(data)
                if (parsed.content) {
                  aiContent += parsed.content
                  setChatMessages(prev => prev.map(m => 
                    m.id === aiMsgId ? { ...m, content: aiContent } : m
                  ))
                }
                if (parsed.conversationId) {
                  setConversationId(parsed.conversationId)
                  // 如果是新会话，刷新会话列表
                  if (!currentSessionId) {
                    await loadSessions()
                  }
                }
                if (parsed.suggestedQuestions) {
                  setSuggestedQuestions(parsed.suggestedQuestions)
                }
              } catch (_e) {
                aiContent += data
                setChatMessages(prev => prev.map(m => 
                  m.id === aiMsgId ? { ...m, content: aiContent } : m
                ))
              }
            }
          }
        }
      }
      
      // 如果是新会话，设置当前会话ID
      if (!currentSessionId && conversationId) {
        // 从会话列表中找到刚创建的会话
        const newSession = sessions.find(s => s.conversationId === conversationId)
        if (newSession) {
          setCurrentSessionId(newSession.id)
        }
      }
      
      // 生成建议问题
      if (aiContent && appInfo?.questionSuggestion !== false) {
        generateSuggestions(userMessage, aiContent)
      }
      
    } catch (error: any) {
      message.error(error.message || '发送失败')
      setChatMessages(prev => prev.filter(m => m.id !== aiMsgId))
    } finally {
      setSending(false)
    }
  }

  // 生成建议问题
  const generateSuggestions = async (userMessage: string, assistantMessage: string) => {
    if (!appInfo?.id || !appInfo?.questionSuggestion) return
    
    setLoadingSuggestions(true)
    try {
      const response = await fetch(`/api/v1/public/web-app/suggestions?token=${token}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          lastUserMessage: userMessage,
          lastAssistantMessage: assistantMessage,
        }),
      })
      
      if (response.ok) {
        const data = await response.json()
        if (data.success && data.data?.questions) {
          setSuggestedQuestions(data.data.questions)
        }
      }
    } catch (error) {
      console.error('生成建议问题失败:', error)
    } finally {
      setLoadingSuggestions(false)
    }
  }

  const handleNewChat = () => {
    // 清除当前会话的 localStorage
    if (token) {
      localStorage.removeItem(`webapp-conversation-${token}`)
      localStorage.removeItem(`webapp-current-session-${token}`)
    }

    // 创建新对话 - 只显示开场白
    setChatMessages(appInfo?.openingMessage ? [{
      id: 'opening',
      role: 'assistant',
      content: appInfo.openingMessage,
      time: new Date().toLocaleTimeString()
    }] : [])
    setConversationId('')
    setCurrentSessionId('')
    setSuggestedQuestions(appInfo?.openingQuestions || [])
  }

  const handleCopyMessage = (content: string) => {
    navigator.clipboard.writeText(content)
    message.success('已复制')
  }

  const handleDeleteSession = async (e: React.MouseEvent, sessionId: string) => {
    e.stopPropagation()

    // 找到要删除的会话
    const sessionToDelete = sessions.find(s => s.id === sessionId)

    // 调用后端 API 删除会话
    if (sessionToDelete?.conversationId) {
      try {
        await fetch(`/api/v1/public/web-app/chat/session/${sessionToDelete.conversationId}?token=${token}`, {
          method: 'DELETE'
        })
        console.log('会话已删除:', sessionToDelete.conversationId)
      } catch (error) {
        console.error('删除会话失败:', error)
      }
    }

    setSessions(prev => prev.filter(s => s.id !== sessionId))
    if (currentSessionId === sessionId) {
      handleNewChat()
    }
  }

  const handleQuestionClick = (question: string) => {
    setInputMessage(question)
  }

  const groupSessionsByDate = (sessions: ChatSession[]) => {
    const today = new Date()
    const todayStr = today.toDateString()
    const weekAgo = new Date(today.getTime() - 7 * 24 * 60 * 60 * 1000)
    const monthAgo = new Date(today.getFullYear(), today.getMonth() - 1, today.getDate())
    
    const groups: { label: string; sessions: ChatSession[] }[] = [
      { label: '今天', sessions: [] },
      { label: '7天内', sessions: [] },
      { label: '更早', sessions: [] },
    ]
    
    sessions.forEach(session => {
      const sessionDate = new Date(session.createdAt)
      if (sessionDate.toDateString() === todayStr) {
        groups[0].sessions.push(session)
      } else if (sessionDate >= weekAgo) {
        groups[1].sessions.push(session)
      } else {
        groups[2].sessions.push(session)
      }
    })
    
    return groups.filter(g => g.sessions.length > 0)
  }

  if (loading) {
    return (
      <div className={styles.loadingContainer}>
        <Spin size="large" />
      </div>
    )
  }

  if (!appInfo) {
    return (
      <div className={styles.errorContainer}>
        <h3>应用不存在或已下线</h3>
        <p style={{ color: '#666' }}>请检查链接是否正确</p>
      </div>
    )
  }

  const sessionGroups = groupSessionsByDate(sessions)

  return (
    <div className={styles.container}>
      {/* 左侧边栏 */}
      <div className={styles.sidebar}>
        <Button 
          className={styles.newChatBtn}
          icon={<PlusOutlined />}
          onClick={handleNewChat}
        >
          开启新对话
        </Button>
        
        <div className={styles.sessionList}>
          {sessionGroups.map(group => (
            <div key={group.label} className={styles.sessionGroup}>
              <div className={styles.groupLabel}>{group.label}</div>
              {group.sessions.map(session => (
                <div
                  key={session.id}
                  className={`${styles.sessionItem} ${currentSessionId === session.id ? styles.active : ''}`}
                  onClick={async () => {
                    // 加载选中的会话
                    setCurrentSessionId(session.id)
                    // 恢复该会话的 conversationId（如果存在）
                    if (session.conversationId) {
                      setConversationId(session.conversationId)
                      // 从后端加载历史消息
                      await loadChatHistory(session.conversationId)
                    } else {
                      setChatMessages([])
                    }
                  }}
                >
                  <span className={styles.sessionDot}></span>
                  <span className={styles.sessionTitle}>{session.title}</span>
                  <DeleteOutlined 
                    className={styles.deleteIcon}
                    onClick={(e) => handleDeleteSession(e, session.id)}
                  />
                </div>
              ))}
            </div>
          ))}
        </div>
      </div>

      {/* 右侧主区域 */}
      <div className={styles.mainArea}>
        {/* 顶部标题 */}
        <div className={styles.header}>
          <div className={styles.appLogo}>
            <Avatar 
              icon={<RobotOutlined />} 
              className={styles.logoAvatar}
            />
            <span className={styles.appName}>{appInfo.name}</span>
          </div>
          <Button 
            icon={<ReloadOutlined />} 
            onClick={handleNewChat}
            className={styles.newChatBtnHeader}
          >
            新对话
          </Button>
        </div>

        {/* 对话区域 */}
        <div className={styles.chatArea}>
          <div className={styles.messagesContainer}>
            {chatMessages.map((msg) => (
              <div
                key={msg.id}
                className={`${styles.messageWrapper} ${msg.role === 'user' ? styles.userMessage : styles.aiMessage}`}
              >
                {msg.role === 'user' ? (
                  // 用户消息
                  <div className={styles.userBubble}>
                    <div className={styles.userContent}>{msg.content}</div>
                    <div className={styles.userActions}>
                      <Tooltip title="复制">
                        <CopyOutlined onClick={() => handleCopyMessage(msg.content)} />
                      </Tooltip>
                      <Tooltip title="编辑">
                        <EditOutlined />
                      </Tooltip>
                    </div>
                  </div>
                ) : (
                  // AI 消息
                  <div className={styles.aiBubble}>
                    {msg.thinking && (
                      <div className={styles.thinkingSection}>
                        <div 
                          className={styles.thinkingHeader}
                          onClick={() => setShowThinking(prev => ({ ...prev, [msg.id]: !prev[msg.id] }))}
                        >
                          <ThunderboltOutlined style={{ color: '#3B82F6' }} />
                          <span>已思考（用时 2 秒）</span>
                          <span className={styles.thinkingToggle}>{showThinking[msg.id] ? '▼' : '▶'}</span>
                        </div>
                        {showThinking[msg.id] && (
                          <div className={styles.thinkingContent}>
                            {msg.thinking}
                          </div>
                        )}
                      </div>
                    )}
                    <div className={styles.aiContent}>
                      {msg.content || (sending && msg.id === chatMessages[chatMessages.length - 1].id ? (
                        <span className={styles.typing}>正在思考...</span>
                      ) : null)}
                    </div>
                    {msg.content && msg.id !== 'opening' && (
                      <div className={styles.aiActions}>
                        <Tooltip title="复制">
                          <CopyOutlined onClick={() => handleCopyMessage(msg.content)} />
                        </Tooltip>
                        <Tooltip title="重试">
                          <ReloadOutlined />
                        </Tooltip>
                        <Tooltip title="有帮助">
                          <LikeOutlined />
                        </Tooltip>
                        <Tooltip title="没帮助">
                          <DislikeOutlined />
                        </Tooltip>
                        <Tooltip title="分享">
                          <ShareAltOutlined />
                        </Tooltip>
                      </div>
                    )}
                  </div>
                )}
              </div>
            ))}
            <div ref={chatEndRef} />
          </div>

          {/* 建议问题 */}
          {(suggestedQuestions.length > 0 || loadingSuggestions) && !sending && (
            <div className={styles.suggestedQuestions}>
              {loadingSuggestions ? (
                <div style={{ color: '#999', padding: '8px 16px' }}>正在生成建议问题...</div>
              ) : (
                suggestedQuestions.map((q, index) => (
                  <div
                    key={index}
                    className={styles.questionChip}
                    onClick={() => handleQuestionClick(q)}
                  >
                    {q}
                  </div>
                ))
              )}
            </div>
          )}
        </div>

        {/* 输入区域 */}
        <div className={styles.inputArea}>
          <div className={styles.inputWrapper}>
            <div className={styles.inputActions}>
              <Button className={styles.actionBtn} icon={<ThunderboltOutlined />}>
                深度思考
              </Button>
              <Button className={styles.actionBtn} icon={<SearchOutlined />}>
                智能搜索
              </Button>
            </div>
            <textarea
              value={inputMessage}
              onChange={(e) => setInputMessage(e.target.value)}
              placeholder={`给 ${appInfo.name} 发送消息`}
              className={styles.input}
              rows={1}
              onKeyDown={(e) => {
                if (e.key === 'Enter' && !e.shiftKey) {
                  e.preventDefault()
                  handleSendMessage()
                }
              }}
            />
            <button
              className={styles.sendBtn}
              onClick={handleSendMessage}
              disabled={sending || !inputMessage.trim()}
            >
              <SendOutlined />
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}

export default WebAppChat