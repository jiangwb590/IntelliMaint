import React, { useState, useEffect } from 'react'
import {
  Modal,
  Tabs,
  List,
  Tag,
  Button,
  Input,
  Empty,
  Spin,
  message,
  Popconfirm,
  Slider,
  Form,
  Space,
  Divider,
  Typography,
  Card,
  Tooltip,
} from 'antd'
import {
  DeleteOutlined,
  SearchOutlined,
  PlusOutlined,
  HistoryOutlined,
  BulbOutlined,
  HeartOutlined,
  CalendarOutlined,
  StarOutlined,
  StarFilled,
  ClockCircleOutlined,
} from '@ant-design/icons'
import { memoryApi, LongTermMemory, MEMORY_TYPE_LABELS, MEMORY_TYPE_COLORS } from '@/services/memoryApi'
import styles from './MemoryManager.module.css'

const { TextArea } = Input
const { Text, Paragraph } = Typography
const { Search } = Input

interface MemoryManagerProps {
  open: boolean
  appId: string
  onClose: () => void
}

const MemoryManager: React.FC<MemoryManagerProps> = ({ open, appId, onClose }) => {
  const [activeTab, setActiveTab] = useState('all')
  const [memories, setMemories] = useState<LongTermMemory[]>([])
  const [loading, setLoading] = useState(false)
  const [searchKeyword, setSearchKeyword] = useState('')
  const [searching, setSearching] = useState(false)
  
  // 添加记忆相关状态
  const [addModalOpen, setAddModalOpen] = useState(false)
  const [addType, setAddType] = useState<'preference' | 'fact'>('fact')
  const [addForm] = Form.useForm()

  // 加载记忆
  const fetchMemories = async () => {
    if (!appId) return
    setLoading(true)
    try {
      const data = await memoryApi.getMemoriesByAppId(appId)
      setMemories(data)
    } catch (error) {
      console.error('Failed to fetch memories:', error)
      message.error('加载记忆失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (open) {
      fetchMemories()
    }
  }, [open, appId])

  // 搜索记忆
  const handleSearch = async (keyword: string) => {
    if (!keyword.trim()) {
      fetchMemories()
      return
    }
    setSearching(true)
    try {
      const data = await memoryApi.searchMemories(appId, keyword)
      setMemories(data)
    } catch (error) {
      message.error('搜索失败')
    } finally {
      setSearching(false)
    }
  }

  // 删除记忆
  const handleDelete = async (memoryId: string) => {
    try {
      await memoryApi.deleteMemory(memoryId)
      message.success('删除成功')
      fetchMemories()
    } catch (error) {
      message.error('删除失败')
    }
  }

  // 清空所有记忆
  const handleClearAll = async () => {
    try {
      await memoryApi.deleteAllMemories(appId)
      message.success('已清空所有记忆')
      setMemories([])
    } catch (error) {
      message.error('操作失败')
    }
  }

  // 更新重要性
  const handleUpdateImportance = async (memoryId: string, score: number) => {
    try {
      await memoryApi.updateImportance(memoryId, score)
      message.success('已更新')
      fetchMemories()
    } catch (error) {
      message.error('更新失败')
    }
  }

  // 添加记忆
  const handleAddMemory = async (values: any) => {
    try {
      if (addType === 'preference') {
        await memoryApi.addPreference(appId, values.content, values.importanceScore)
      } else {
        const keywords = values.keywords ? values.keywords.split(',').map((k: string) => k.trim()).filter(Boolean) : undefined
        await memoryApi.addFact(appId, values.content, values.importanceScore, keywords)
      }
      message.success('添加成功')
      setAddModalOpen(false)
      addForm.resetFields()
      fetchMemories()
    } catch (error) {
      message.error('添加失败')
    }
  }

  // 过滤记忆
  const filteredMemories = activeTab === 'all' 
    ? memories 
    : memories.filter(m => m.memoryType === activeTab)

  // 获取记忆类型图标
  const getTypeIcon = (type: string) => {
    switch (type) {
      case 'summary':
        return <HistoryOutlined />
      case 'fact':
        return <BulbOutlined />
      case 'preference':
        return <HeartOutlined />
      case 'event':
        return <CalendarOutlined />
      default:
        return <HistoryOutlined />
    }
  }

  // 格式化时间
  const formatTime = (time?: string) => {
    if (!time) return '-'
    const date = new Date(time)
    return date.toLocaleString('zh-CN', { 
      month: '2-digit', 
      day: '2-digit', 
      hour: '2-digit', 
      minute: '2-digit' 
    })
  }

  return (
    <>
      <Modal
        title={
          <Space>
            <HistoryOutlined />
            <span>长期记忆管理</span>
            <Tag color="blue">{memories.length} 条记忆</Tag>
          </Space>
        }
        open={open}
        onCancel={onClose}
        footer={[
          <Button key="add" icon={<PlusOutlined />} onClick={() => setAddModalOpen(true)}>
            添加记忆
          </Button>,
          <Popconfirm
            key="clear"
            title="确定要清空所有记忆吗？"
            description="此操作不可恢复"
            onConfirm={handleClearAll}
            okText="确定"
            cancelText="取消"
          >
            <Button danger>清空所有</Button>
          </Popconfirm>,
          <Button key="close" onClick={onClose}>
            关闭
          </Button>,
        ]}
        width={800}
        className={styles.memoryModal}
      >
        <div className={styles.searchBar}>
          <Search
            placeholder="搜索记忆内容或关键词..."
            allowClear
            enterButton={<SearchOutlined />}
            loading={searching}
            onSearch={handleSearch}
            value={searchKeyword}
            onChange={(e) => setSearchKeyword(e.target.value)}
          />
        </div>

        <Tabs activeKey={activeTab} onChange={setActiveTab}>
          <Tabs.TabPane tab="全部" key="all" />
          <Tabs.TabPane tab={<><HistoryOutlined /> 摘要</>} key="summary" />
          <Tabs.TabPane tab={<><BulbOutlined /> 事实</>} key="fact" />
          <Tabs.TabPane tab={<><HeartOutlined /> 偏好</>} key="preference" />
          <Tabs.TabPane tab={<><CalendarOutlined /> 事件</>} key="event" />
        </Tabs>

        <Spin spinning={loading}>
          <div className={styles.memoryList}>
            {filteredMemories.length === 0 ? (
              <Empty description="暂无记忆" />
            ) : (
              <List
                dataSource={filteredMemories}
                renderItem={(item) => (
                  <List.Item className={styles.memoryItem}>
                    <Card size="small" className={styles.memoryCard}>
                      <div className={styles.memoryHeader}>
                        <Space>
                          <Tag color={MEMORY_TYPE_COLORS[item.memoryType]} icon={getTypeIcon(item.memoryType)}>
                            {MEMORY_TYPE_LABELS[item.memoryType]}
                          </Tag>
                          <Tooltip title="重要性">
                            <span className={styles.importanceScore}>
                              <StarFilled style={{ color: '#faad14', marginRight: 4 }} />
                              {(item.importanceScore * 100).toFixed(0)}%
                            </span>
                          </Tooltip>
                          <Tooltip title="访问次数">
                            <span className={styles.accessCount}>
                              <ClockCircleOutlined style={{ marginRight: 4 }} />
                              {item.accessCount} 次
                            </span>
                          </Tooltip>
                        </Space>
                        <Space>
                          <Slider
                            className={styles.importanceSlider}
                            min={0}
                            max={100}
                            value={item.importanceScore * 100}
                            onChange={(v) => handleUpdateImportance(item.id, v / 100)}
                            tooltip={{ formatter: (v) => `${v}%` }}
                          />
                          <Popconfirm
                            title="确定删除此记忆？"
                            onConfirm={() => handleDelete(item.id)}
                            okText="确定"
                            cancelText="取消"
                          >
                            <Button type="text" danger icon={<DeleteOutlined />} size="small" />
                          </Popconfirm>
                        </Space>
                      </div>
                      <Paragraph ellipsis={{ rows: 3, expandable: true, symbol: '展开' }} className={styles.memoryContent}>
                        {item.content}
                      </Paragraph>
                      {item.keywords && item.keywords.length > 0 && (
                        <div className={styles.keywords}>
                          {item.keywords.map((kw, idx) => (
                            <Tag key={idx} className={styles.keywordTag}>{kw}</Tag>
                          ))}
                        </div>
                      )}
                      <div className={styles.memoryMeta}>
                        <Text type="secondary">
                          创建于 {formatTime(item.createdAt)}
                        </Text>
                        {item.lastUsedAt && (
                          <Text type="secondary">
                            · 最后使用 {formatTime(item.lastUsedAt)}
                          </Text>
                        )}
                      </div>
                    </Card>
                  </List.Item>
                )}
              />
            )}
          </div>
        </Spin>
      </Modal>

      {/* 添加记忆弹窗 */}
      <Modal
        title="添加记忆"
        open={addModalOpen}
        onCancel={() => {
          setAddModalOpen(false)
          addForm.resetFields()
        }}
        onOk={() => addForm.submit()}
        okText="添加"
        cancelText="取消"
      >
        <Form form={addForm} layout="vertical" onFinish={handleAddMemory}>
          <Form.Item label="记忆类型">
            <Space>
              <Button
                type={addType === 'fact' ? 'primary' : 'default'}
                icon={<BulbOutlined />}
                onClick={() => setAddType('fact')}
              >
                关键事实
              </Button>
              <Button
                type={addType === 'preference' ? 'primary' : 'default'}
                icon={<HeartOutlined />}
                onClick={() => setAddType('preference')}
              >
                用户偏好
              </Button>
            </Space>
          </Form.Item>
          
          <Form.Item
            label={addType === 'preference' ? '偏好内容' : '事实内容'}
            name="content"
            rules={[{ required: true, message: '请输入内容' }]}
          >
            <TextArea rows={4} placeholder={addType === 'preference' ? '例如：用户喜欢简洁的回答方式' : '例如：用户的生日是3月15日'} />
          </Form.Item>
          
          {addType === 'fact' && (
            <Form.Item label="关键词（逗号分隔）" name="keywords">
              <Input placeholder="例如：生日, 个人信息" />
            </Form.Item>
          )}
          
          <Form.Item label="重要性" name="importanceScore" initialValue={0.6}>
            <Slider
              min={0}
              max={100}
              tooltip={{ formatter: (v) => `${v}%` }}
            />
          </Form.Item>
        </Form>
      </Modal>
    </>
  )
}

export default MemoryManager
