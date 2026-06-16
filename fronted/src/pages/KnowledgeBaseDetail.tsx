import React, { useState, useEffect } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import {
  Card,
  Typography,
  Button,
  Tabs,
  Table,
  Tag,
  Input,
  Upload,
  message,
  Spin,
  Empty,
  Descriptions,
  Popconfirm,
  Slider,
  Switch,
  Form,
  Select,
  Space,
  Tooltip,
  Modal,
  Radio,
} from 'antd'
import {
  ArrowLeftOutlined,
  UploadOutlined,
  FileTextOutlined,
  DeleteOutlined,
  SearchOutlined,
  SettingOutlined,
  InfoCircleOutlined,
  ReloadOutlined,
  DatabaseOutlined,
  UnorderedListOutlined,
  EditOutlined,
  SyncOutlined,
  WarningOutlined,
} from '@ant-design/icons'
import type { TabsProps } from 'antd'
import type { KnowledgeBase, Document } from '@/types'
import { knowledgeApi } from '@/services/knowledgeApi'
import DocumentUploadWizard from '@/components/DocumentUploadWizard'
import DocumentChunks from '@/components/DocumentChunks'
import styles from './KnowledgeBaseDetail.module.css'

const { Title, Text, Paragraph } = Typography
const { TextArea } = Input
const { Option } = Select

const KnowledgeBaseDetail: React.FC = () => {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [knowledgeBase, setKnowledgeBase] = useState<KnowledgeBase | null>(null)
  const [documents, setDocuments] = useState<Document[]>([])
  const [loading, setLoading] = useState(false)
  const [docLoading, setDocLoading] = useState(false)
  const [activeTab, setActiveTab] = useState('files')
  const [searchQuery, setSearchQuery] = useState('')
  const [searchResults, setSearchResults] = useState<any[]>([])
  const [searching, setSearching] = useState(false)
  const [searchType, setSearchType] = useState<'vector' | 'text' | 'hybrid'>('hybrid')
  const [uploadWizardVisible, setUploadWizardVisible] = useState(false)
  const [chunksDrawerVisible, setChunksDrawerVisible] = useState(false)
  const [selectedDocument, setSelectedDocument] = useState<Document | null>(null)

  // 重命名文档
  const [editingDoc, setEditingDoc] = useState<Document | null>(null)
  const [newFileName, setNewFileName] = useState('')
  const [isRenameModalOpen, setIsRenameModalOpen] = useState(false)

  // 同步到故障知识库
  const [syncModalVisible, setSyncModalVisible] = useState(false)
  const [syncingDoc, setSyncingDoc] = useState<Document | null>(null)
  const [equipmentId, setEquipmentId] = useState<string>('')

  // 召回设置
  const [recallSettings, setRecallSettings] = useState({
    topK: 5,
    similarityThreshold: 0.0,
    vectorWeight: 0.6,
    rerankEnabled: false,
    rerankModel: 'default',
  })

  // 获取知识库详情
  const fetchKnowledgeBase = async () => {
    if (!id) return
    setLoading(true)
    try {
      const response = await knowledgeApi.getKnowledgeBase(id)
      setKnowledgeBase(response)
    } catch (error) {
      console.error('Failed to fetch knowledge base:', error)
      message.error('获取知识库详情失败')
    } finally {
      setLoading(false)
    }
  }

  // 获取文档列表
  const fetchDocuments = async () => {
    if (!id) return
    setDocLoading(true)
    try {
      const response = await knowledgeApi.getDocuments(id)
      setDocuments(response.content)
    } catch (error) {
      console.error('Failed to fetch documents:', error)
    } finally {
      setDocLoading(false)
    }
  }

  useEffect(() => {
    fetchKnowledgeBase()
    fetchDocuments()
  }, [id])

  // 删除文档
  const handleDeleteDocument = async (docId: string) => {
    if (!id) return
    try {
      await knowledgeApi.deleteDocument(id, docId)
      message.success('文档已删除')
      fetchDocuments()
    } catch (error) {
      message.error('删除文档失败')
    }
  }

  // 查看文档分片
  const handleViewChunks = (record: Document) => {
    setSelectedDocument(record)
    setChunksDrawerVisible(true)
  }

  // 重命名文档
  const handleRename = (record: Document) => {
    setEditingDoc(record)
    setNewFileName(record.name || record.fileName || '')
    setIsRenameModalOpen(true)
  }

  const handleSaveRename = async () => {
    if (!id || !editingDoc || !newFileName.trim()) return
    try {
      await knowledgeApi.renameDocument(id, editingDoc.id, newFileName.trim())
      message.success('文档已重命名')
      setIsRenameModalOpen(false)
      setEditingDoc(null)
      setNewFileName('')
      fetchDocuments()
    } catch (error) {
      console.error('Failed to rename document:', error)
      message.error('重命名失败')
    }
  }

  // 打开同步弹窗
  const handleOpenSyncModal = (record: Document) => {
    setSyncingDoc(record)
    setEquipmentId('')
    setSyncModalVisible(true)
  }

  // 执行同步
  const handleSync = async () => {
    if (!syncingDoc) return
    try {
      await knowledgeApi.syncToFaultKnowledge(syncingDoc.id, equipmentId || undefined)
      message.success('同步成功')
      setSyncModalVisible(false)
      setSyncingDoc(null)
      setEquipmentId('')
    } catch (error) {
      console.error('Failed to sync:', error)
      message.error('同步失败')
    }
  }

  // 检索测试
  const handleSearch = async () => {
    if (!id || !searchQuery.trim()) return
    setSearching(true)
    try {
      const response = await knowledgeApi.searchKnowledgeBase(
        id, 
        searchQuery, 
        recallSettings.topK,
        searchType,
        recallSettings.similarityThreshold,
        recallSettings.vectorWeight,
        recallSettings.rerankEnabled,
        recallSettings.rerankModel
      )
      setSearchResults(response || [])
    } catch (error) {
      console.error('Search failed:', error)
      message.error('检索失败')
    } finally {
      setSearching(false)
    }
  }

  // 文档表格列
  const documentColumns = [
    {
      title: '文档名称',
      dataIndex: 'fileName',
      key: 'fileName',
      render: (fileName: string, record: Document) => (
        <Space>
          <FileTextOutlined />
          <span>{fileName || record.name}</span>
        </Space>
      ),
    },
    {
      title: '类型',
      dataIndex: 'fileType',
      key: 'fileType',
      width: 100,
      render: (fileType: string, record: Document) => {
        const type = fileType || record.type || ''
        // 提取文件扩展名
        const ext = type.split('/').pop()?.toUpperCase() || type
        return <Tag color="blue">{ext}</Tag>
      },
    },
    {
      title: '大小',
      dataIndex: 'fileSize',
      key: 'fileSize',
      width: 100,
      render: (fileSize: number, record: Document) => {
        const size = fileSize || record.size || 0
        return `${(size / 1024).toFixed(1)} KB`
      },
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 120,
      render: (status: string) => {
        const statusMap: Record<string, { color: string; text: string }> = {
          pending: { color: 'default', text: '待处理' },
          processing: { color: 'processing', text: '处理中' },
          completed: { color: 'success', text: '已完成' },
          failed: { color: 'error', text: '失败' },
        }
        const { color, text } = statusMap[status] || { color: 'default', text: status }
        return <Tag color={color}>{text}</Tag>
      },
    },
    {
      title: '分片数',
      dataIndex: 'chunkCount',
      key: 'chunkCount',
      width: 100,
      render: (count: number) => count?.toLocaleString() || '-',
    },
    {
      title: '字符数',
      dataIndex: 'charCount',
      key: 'charCount',
      width: 100,
      render: (count: number) => count?.toLocaleString() || '-',
    },
    {
      title: '上传时间',
      dataIndex: 'createdAt',
      key: 'createdAt',
      width: 180,
      render: (date: string) => new Date(date).toLocaleString(),
    },
    {
      title: '同步状态',
      key: 'verificationStatus',
      width: 120,
      render: (_: any, record: Document) => {
        const vs = (record as any).verificationStatus as string | undefined
        if (!vs) return null
        const vsMap: Record<string, { color: string; text: string; icon?: React.ReactNode }> = {
          valid: { color: 'success', text: '有效' },
          pending_review: { color: 'orange', text: '待审核', icon: <WarningOutlined /> },
          expiring_soon: { color: 'warning', text: '即将过期' },
          expired: { color: 'error', text: '已过期' },
        }
        const cfg = vsMap[vs]
        if (!cfg) return <Tag>{vs}</Tag>
        return (
          <Tag color={cfg.color}>
            {cfg.icon && <span style={{ marginRight: 4 }}>{cfg.icon}</span>}
            {cfg.text}
          </Tag>
        )
      },
    },
    {
      title: '操作',
      key: 'action',
      width: 280,
      render: (_: any, record: Document) => (
        <Space>
          <Tooltip title="查看分片">
            <Button
              type="text"
              icon={<UnorderedListOutlined />}
              size="small"
              onClick={() => handleViewChunks(record)}
            >
              分片
            </Button>
          </Tooltip>
          <Tooltip title="同步到故障知识库">
            <Button
              type="text"
              icon={<SyncOutlined />}
              size="small"
              onClick={() => handleOpenSyncModal(record)}
            >
              同步
            </Button>
          </Tooltip>
          <Tooltip title="重命名">
            <Button
              type="text"
              icon={<EditOutlined />}
              size="small"
              onClick={() => handleRename(record)}
            >
              重命名
            </Button>
          </Tooltip>
          <Popconfirm
            title="确定删除此文档吗？"
            onConfirm={() => handleDeleteDocument(record.id)}
            okText="确定"
            cancelText="取消"
          >
            <Button type="text" danger icon={<DeleteOutlined />} size="small">
              删除
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ]

  // Tab items
  const tabItems: TabsProps['items'] = [
    {
      key: 'files',
      label: (
        <span>
          <FileTextOutlined />
          文件
        </span>
      ),
      children: (
        <div className={styles.tabContent}>
          <div className={styles.tabHeader}>
            <div className={styles.tabActions}>
              <Button
                type="primary"
                icon={<UploadOutlined />}
                onClick={() => setUploadWizardVisible(true)}
              >
                上传文档
              </Button>
            </div>
            <Text type="secondary">共 {documents.length} 个文档</Text>
          </div>
          <Table
            columns={documentColumns}
            dataSource={documents}
            rowKey="id"
            loading={docLoading}
            pagination={{ pageSize: 10 }}
          />
        </div>
      ),
    },
    {
      key: 'search',
      label: (
        <span>
          <SearchOutlined />
          检索测试
        </span>
      ),
      children: (
        <div className={styles.tabContent}>
          <div className={styles.searchBox}>
            <div className={styles.searchTypeSelector} style={{ marginBottom: 16 }}>
              <Radio.Group 
                value={searchType} 
                onChange={(e) => setSearchType(e.target.value)}
                buttonStyle="solid"
              >
                <Radio.Button value="vector">向量检索</Radio.Button>
                <Radio.Button value="text">全文检索</Radio.Button>
                <Radio.Button value="hybrid">混合检索</Radio.Button>
              </Radio.Group>
              <Text type="secondary" style={{ marginLeft: 16, fontSize: 12 }}>
                {searchType === 'vector' && '基于语义相似度检索'}
                {searchType === 'text' && '基于关键词匹配检索'}
                {searchType === 'hybrid' && '向量+全文综合检索'}
              </Text>
            </div>
            <TextArea
              placeholder="输入测试问题，查看知识库检索效果..."
              rows={3}
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className={styles.searchInput}
            />
            <Button
              type="primary"
              icon={<SearchOutlined />}
              onClick={handleSearch}
              loading={searching}
              disabled={!searchQuery.trim()}
            >
              检索测试
            </Button>
          </div>

          <div className={styles.searchResults}>
            {searchResults.length > 0 ? (
              <>
                <Title level={5}>检索结果（共 {searchResults.length} 条）</Title>
                {searchResults.map((result, index) => {
                  // 通过 documentId 查找文档名称
                  const doc = documents.find(d => d.id === result.documentId)
                  const docName = doc?.fileName || doc?.name || '未知文档'
                  // 使用 score 字段，如果没有则使用 vectorScore 或 textScore
                  const score = result.score || result.vectorScore || result.textScore || 0
                  return (
                    <Card key={index} className={styles.resultCard} size="small">
                      <div className={styles.resultHeader}>
                        <Tag color="blue">{(score * 100).toFixed(1)}% 匹配</Tag>
                        <Text type="secondary">来自：{docName}</Text>
                      </div>
                      <Paragraph className={styles.resultContent}>{result.content}</Paragraph>
                    </Card>
                  )
                })}
              </>
            ) : (
              <Empty description="暂无检索结果，请输入问题进行测试" />
            )}
          </div>
        </div>
      ),
    },
    {
      key: 'settings',
      label: (
        <span>
          <SettingOutlined />
          召回设置
        </span>
      ),
      children: (
        <div className={styles.tabContent}>
          <Card title="检索配置" className={styles.settingsCard}>
            <Form layout="vertical">
              <Form.Item label="TopK（返回结果数量）">
                <Slider
                  min={1}
                  max={20}
                  value={recallSettings.topK}
                  onChange={(value) => setRecallSettings({ ...recallSettings, topK: value })}
                  marks={{ 1: '1', 5: '5', 10: '10', 15: '15', 20: '20' }}
                />
              </Form.Item>

              <Form.Item label="相似度阈值">
                <Slider
                  min={0}
                  max={1}
                  step={0.05}
                  value={recallSettings.similarityThreshold}
                  onChange={(value) =>
                    setRecallSettings({ ...recallSettings, similarityThreshold: value })
                  }
                  marks={{ 0: '0', 0.5: '0.5', 0.7: '0.7', 0.9: '0.9', 1: '1' }}
                />
                <Text type="secondary">低于此相似度的结果将被过滤，0表示不过滤</Text>
              </Form.Item>

              <Form.Item 
                label="混合检索权重"
                extra={
                  <Text type="secondary">
                    向量检索权重: {(recallSettings.vectorWeight * 100).toFixed(0)}%， 
                    文本检索权重: {((1 - recallSettings.vectorWeight) * 100).toFixed(0)}%
                  </Text>
                }
              >
                <Slider
                  min={0}
                  max={1}
                  step={0.1}
                  value={recallSettings.vectorWeight}
                  onChange={(value) =>
                    setRecallSettings({ ...recallSettings, vectorWeight: value })
                  }
                  marks={{ 
                    0: '纯文本', 
                    0.3: '30%', 
                    0.5: '50%', 
                    0.7: '70%', 
                    1: '纯向量' 
                  }}
                />
                <Text type="secondary">仅在使用混合检索时生效</Text>
              </Form.Item>

              <Form.Item label="重排序">
                <Space>
                  <Switch
                    checked={recallSettings.rerankEnabled}
                    onChange={(checked) =>
                      setRecallSettings({ ...recallSettings, rerankEnabled: checked })
                    }
                  />
                  <Text>启用重排序模型优化结果</Text>
                </Space>
              </Form.Item>

              {recallSettings.rerankEnabled && (
                <Form.Item label="重排序模型">
                  <Select
                    value={recallSettings.rerankModel}
                    onChange={(value) =>
                      setRecallSettings({ ...recallSettings, rerankModel: value })
                    }
                    style={{ width: 300 }}
                  >
                    <Option value="default">默认重排序模型</Option>
                    <Option value="bge-reranker">BGE Reranker</Option>
                    <Option value="cohere-rerank">Cohere Rerank</Option>
                  </Select>
                </Form.Item>
              )}
            </Form>
          </Card>

          <Card title="Embedding模型" className={styles.settingsCard}>
            <Form layout="vertical">
              <Form.Item
                label="当前模型"
                extra="更换模型后，需要重新向量化所有文档"
              >
                <Select defaultValue="dashscope-embedding-v2" style={{ width: 300 }}>
                  <Option value="dashscope-embedding-v1">阿里百炼 text-embedding-v1</Option>
                  <Option value="dashscope-embedding-v2">阿里百炼 text-embedding-v2</Option>
                  <Option value="dashscope-embedding-v3">阿里百炼 text-embedding-v3</Option>
                  <Option value="openai-ada-002">OpenAI text-embedding-ada-002</Option>
                </Select>
              </Form.Item>
            </Form>
          </Card>
        </div>
      ),
    },
  ]

  if (loading) {
    return (
      <div className={styles.loadingContainer}>
        <Spin size="large" />
      </div>
    )
  }

  if (!knowledgeBase) {
    return (
      <div className={styles.emptyContainer}>
        <Empty description="知识库不存在或已被删除" />
        <Button type="primary" onClick={() => navigate('/knowledge-base')}>
          返回知识库列表
        </Button>
      </div>
    )
  }

  return (
    <div className={styles.container}>
      {/* 文档上传向导 */}
      <DocumentUploadWizard
        visible={uploadWizardVisible}
        knowledgeBaseId={id || ''}
        onCancel={() => setUploadWizardVisible(false)}
        onSuccess={() => {
          setUploadWizardVisible(false)
          fetchDocuments()
        }}
      />

      {/* 文档分片管理 */}
      <DocumentChunks
        visible={chunksDrawerVisible}
        document={selectedDocument}
        knowledgeBaseId={id || ''}
        onClose={() => {
          setChunksDrawerVisible(false)
          setSelectedDocument(null)
        }}
        onRefresh={fetchDocuments}
      />

      {/* 重命名文档弹窗 */}
      <Modal
        title="重命名文档"
        open={isRenameModalOpen}
        onOk={handleSaveRename}
        onCancel={() => {
          setIsRenameModalOpen(false)
          setEditingDoc(null)
          setNewFileName('')
        }}
        okButtonProps={{ disabled: !newFileName.trim() }}
      >
        <Input
          placeholder="请输入新文件名"
          value={newFileName}
          onChange={(e) => setNewFileName(e.target.value)}
          onPressEnter={handleSaveRename}
        />
      </Modal>

      {/* 同步到故障知识库弹窗 */}
      <Modal
        title="同步到故障知识库"
        open={syncModalVisible}
        onOk={handleSync}
        onCancel={() => {
          setSyncModalVisible(false)
          setSyncingDoc(null)
          setEquipmentId('')
        }}
      >
        <p>将文档 <strong>{syncingDoc?.fileName}</strong> 同步到故障知识库</p>
        <Form.Item label="关联设备ID（可选）">
          <Input
            placeholder="输入设备ID（留空则不关联设备）"
            value={equipmentId}
            onChange={(e) => setEquipmentId(e.target.value)}
          />
        </Form.Item>
      </Modal>

      {/* 顶部导航 */}
      <div className={styles.header}>
        <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/knowledge-base')}>
          返回列表
        </Button>
      </div>

      <div className={styles.content}>
        {/* 左侧信息卡片 */}
        <div className={styles.leftSidebar}>
          <Card className={styles.infoCard}>
            <div className={styles.infoHeader}>
              {knowledgeBase.icon ? (
                <img src={knowledgeBase.icon} alt="" className={styles.kbIcon} />
              ) : (
                <div className={styles.kbIconPlaceholder}>
                  <DatabaseOutlined />
                </div>
              )}
              <Title level={4} className={styles.kbName}>
                {knowledgeBase.name}
              </Title>
            </div>
            <Paragraph type="secondary" className={styles.kbDesc}>
              {knowledgeBase.description || '暂无描述'}
            </Paragraph>
            <Descriptions column={1} size="small" className={styles.kbMeta}>
              <Descriptions.Item label="文档数量">{knowledgeBase.documentCount || 0}</Descriptions.Item>
              <Descriptions.Item label="总字符数">
                {(knowledgeBase.totalTokens || 0).toLocaleString()}
              </Descriptions.Item>
              <Descriptions.Item label="创建时间">
                {new Date(knowledgeBase.createdAt).toLocaleDateString()}
              </Descriptions.Item>
            </Descriptions>
          </Card>
        </div>

        {/* 右侧内容区 */}
        <div className={styles.rightContent}>
          <Tabs
            activeKey={activeTab}
            onChange={setActiveTab}
            items={tabItems}
            className={styles.tabs}
          />
        </div>
      </div>
    </div>
  )
}

export default KnowledgeBaseDetail
