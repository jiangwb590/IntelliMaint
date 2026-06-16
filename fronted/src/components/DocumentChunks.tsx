import React, { useState, useEffect } from 'react'
import {
  Drawer,
  List,
  Card,
  Typography,
  Tag,
  Button,
  Input,
  message,
  Popconfirm,
  Empty,
  Spin,
  Pagination,
  Tooltip,
  Modal,
  Form,
  Switch,
  Space,
} from 'antd'
import {
  FileTextOutlined,
  EditOutlined,
  DeleteOutlined,
  ReloadOutlined,
  TagsOutlined,
  InfoCircleOutlined,
  PlusOutlined,
  SearchOutlined,
} from '@ant-design/icons'
import type { Document, DocumentChunk } from '@/types'
import { knowledgeApi } from '@/services/knowledgeApi'
import styles from './DocumentChunks.module.css'

const { Title, Text, Paragraph } = Typography
const { TextArea } = Input

interface DocumentChunksProps {
  visible: boolean
  document: Document | null
  knowledgeBaseId: string
  onClose: () => void
  onRefresh: () => void
}

const DocumentChunks: React.FC<DocumentChunksProps> = ({
  visible,
  document,
  knowledgeBaseId,
  onClose,
  onRefresh,
}) => {
  const [chunks, setChunks] = useState<DocumentChunk[]>([])
  const [allChunks, setAllChunks] = useState<DocumentChunk[]>([])
  const [loading, setLoading] = useState(false)
  const [pagination, setPagination] = useState({
    current: 1,
    pageSize: 10,
    total: 0,
  })
  const [searchQuery, setSearchQuery] = useState('')

  // 编辑分片
  const [editingChunk, setEditingChunk] = useState<DocumentChunk | null>(null)
  const [isEditModalOpen, setIsEditModalOpen] = useState(false)
  const [editForm] = Form.useForm()

  // 添加分片
  const [isAddModalOpen, setIsAddModalOpen] = useState(false)
  const [addForm] = Form.useForm()

  // 获取分片列表
  const fetchChunks = async (page = 1, pageSize = 10) => {
    if (!document) return
    setLoading(true)
    try {
      const response = await knowledgeApi.getDocumentChunks(
        knowledgeBaseId,
        document.id,
        { page: page - 1, size: pageSize }
      )
      const content = response.content || []
      setChunks(content)
      setAllChunks(content)
      setPagination({
        current: response.number + 1,
        pageSize: response.size,
        total: response.totalElements,
      })
    } catch (error) {
      console.error('Failed to fetch chunks:', error)
      message.error('获取分片列表失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (visible && document) {
      fetchChunks()
      setSearchQuery('')
    }
  }, [visible, document])

  // 搜索分片
  const handleSearch = (query: string) => {
    setSearchQuery(query)
    if (!query.trim()) {
      setChunks(allChunks)
      return
    }
    const filtered = allChunks.filter(
      (chunk) =>
        chunk.content.toLowerCase().includes(query.toLowerCase()) ||
        chunk.keywords?.some((kw) => kw.toLowerCase().includes(query.toLowerCase()))
    )
    setChunks(filtered)
  }

  // 处理分页变化
  const handlePageChange = (page: number, pageSize?: number) => {
    fetchChunks(page, pageSize || pagination.pageSize)
  }

  // 打开编辑弹窗
  const handleEdit = (chunk: DocumentChunk) => {
    setEditingChunk(chunk)
    editForm.setFieldsValue({
      content: chunk.content,
      keywords: chunk.keywords?.join(',') || '',
    })
    setIsEditModalOpen(true)
  }

  // 保存编辑
  const handleSaveEdit = async (values: { content: string; keywords: string }) => {
    if (!document || !editingChunk) return
    try {
      const keywords = values.keywords
        .split(/[,，]/)
        .map((k) => k.trim())
        .filter((k) => k)
      await knowledgeApi.updateDocumentChunk(
        knowledgeBaseId,
        document.id,
        editingChunk.id,
        { content: values.content, keywords }
      )
      message.success('分片已更新')
      setIsEditModalOpen(false)
      setEditingChunk(null)
      editForm.resetFields()
      fetchChunks(pagination.current, pagination.pageSize)
      onRefresh()
    } catch (error) {
      console.error('Failed to update chunk:', error)
      message.error('更新分片失败')
    }
  }

  // 切换分片启用状态
  const handleToggleEnabled = async (chunk: DocumentChunk, enabled: boolean) => {
    if (!document) return
    try {
      await knowledgeApi.updateDocumentChunk(
        knowledgeBaseId,
        document.id,
        chunk.id,
        { enabled }
      )
      message.success(enabled ? '分片已启用' : '分片已禁用')
      fetchChunks(pagination.current, pagination.pageSize)
    } catch (error) {
      console.error('Failed to toggle chunk:', error)
      message.error('操作失败')
    }
  }

  // 删除分片
  const handleDelete = async (chunkId: string) => {
    if (!document) return
    try {
      await knowledgeApi.deleteDocumentChunk(knowledgeBaseId, document.id, chunkId)
      message.success('分片已删除')
      fetchChunks(pagination.current, pagination.pageSize)
      onRefresh()
    } catch (error) {
      console.error('Failed to delete chunk:', error)
      message.error('删除分片失败')
    }
  }

  // 添加分片
  const handleAdd = async (values: { content: string; keywords: string }) => {
    if (!document) return
    try {
      const keywords = values.keywords
        .split(/[,，]/)
        .map((k) => k.trim())
        .filter((k) => k)
      await knowledgeApi.createDocumentChunk(knowledgeBaseId, document.id, {
        content: values.content,
        keywords,
      })
      message.success('分片已添加')
      setIsAddModalOpen(false)
      addForm.resetFields()
      fetchChunks()
      onRefresh()
    } catch (error) {
      console.error('Failed to add chunk:', error)
      message.error('添加分片失败')
    }
  }

  // 重新分片
  const handleRechunk = () => {
    if (!document) return
    Modal.confirm({
      title: '重新分片文档',
      content: '重新分片将删除现有分片并重新处理文档，此操作不可恢复。是否继续？',
      okText: '确认',
      okType: 'danger',
      cancelText: '取消',
      onOk: async () => {
        try {
          await knowledgeApi.rechunkDocument(knowledgeBaseId, document.id, {
            segmentMode: 'auto',
            chunkSize: 500,
            chunkOverlap: 50,
          })
          message.success('重新分片已启动')
          fetchChunks()
          onRefresh()
        } catch (error) {
          console.error('Failed to rechunk:', error)
          message.error('重新分片失败')
        }
      },
    })
  }

  // 渲染分片卡片
  const renderChunkCard = (chunk: DocumentChunk) => (
    <List.Item key={chunk.id} className={styles.chunkItem}>
      <Card
        className={`${styles.chunkCard} ${chunk.enabled === false ? styles.chunkDisabled : ''}`}
        size="small"
      >
        <div className={styles.chunkHeader}>
          <div className={styles.chunkIndex}>
            <Tag color={chunk.enabled === false ? 'default' : 'blue'}>
              #{(chunk.chunkIndex ?? chunk.index ?? 0) + 1}
            </Tag>
            <Text type="secondary" className={styles.chunkMeta}>
              {chunk.charCount} 字符
              {chunk.tokens && ` · ${chunk.tokens} Tokens`}
            </Text>
          </div>
          <div className={styles.chunkActions}>
            <Switch
              checked={chunk.enabled !== false}
              onChange={(checked) => handleToggleEnabled(chunk, checked)}
              checkedChildren="启用"
              unCheckedChildren="禁用"
              size="small"
            />
            <Tooltip title="编辑">
              <Button
                type="text"
                icon={<EditOutlined />}
                onClick={() => handleEdit(chunk)}
                size="small"
              />
            </Tooltip>
            <Popconfirm
              title="确定删除此分片吗？"
              description="删除后无法恢复"
              onConfirm={() => handleDelete(chunk.id)}
              okText="确定"
              cancelText="取消"
            >
              <Button type="text" danger icon={<DeleteOutlined />} size="small" />
            </Popconfirm>
          </div>
        </div>

        <Paragraph
          className={`${styles.chunkContent} ${chunk.enabled === false ? styles.contentDisabled : ''}`}
          ellipsis={{ rows: 4, expandable: true }}
        >
          {chunk.content}
        </Paragraph>

        {chunk.keywords && chunk.keywords.length > 0 && (
          <div className={styles.chunkKeywords}>
            <TagsOutlined className={styles.keywordIcon} />
            {chunk.keywords.slice(0, 8).map((keyword, idx) => (
              <Tag
                key={idx}
                className={styles.keywordTag}
                color={chunk.enabled === false ? 'default' : undefined}
              >
                {keyword}
              </Tag>
            ))}
            {chunk.keywords.length > 8 && (
              <Tag>+{chunk.keywords.length - 8}</Tag>
            )}
          </div>
        )}
      </Card>
    </List.Item>
  )

  return (
    <>
      <Drawer
        title={
          <div className={styles.drawerTitle}>
            <FileTextOutlined className={styles.titleIcon} />
            <div className={styles.titleContent}>
              <Title level={5} className={styles.titleText}>
                文档分片
              </Title>
              <Text type="secondary" className={styles.titleSubtitle}>
                {document?.name}
              </Text>
            </div>
          </div>
        }
        placement="right"
        width={800}
        open={visible}
        onClose={onClose}
        className={styles.chunksDrawer}
        extra={
          <Space>
            <Button icon={<ReloadOutlined />} onClick={handleRechunk}>重新分片</Button>
            <Button
              type="primary"
              icon={<PlusOutlined />}
              onClick={() => setIsAddModalOpen(true)}
              disabled={!document || document.status !== 'completed'}
            >
              添加分片
            </Button>
          </Space>
        }
      >
        <Spin spinning={loading}>
          <div className={styles.searchBox}>
            <Input.Search
              placeholder="搜索分片内容或关键词..."
              value={searchQuery}
              onChange={(e) => handleSearch(e.target.value)}
              prefix={<SearchOutlined />}
              allowClear
            />
          </div>

          {chunks.length > 0 ? (
            <>
              <div className={styles.chunksInfo}>
                <InfoCircleOutlined />
                <Text type="secondary">
                  共 {pagination.total} 个分片，建议每个分片保持在 300-800 字符以获得最佳检索效果
                </Text>
              </div>
              <List
                className={styles.chunksList}
                dataSource={chunks}
                renderItem={renderChunkCard}
                split={false}
              />
              {!searchQuery && (
                <div className={styles.pagination}>
                  <Pagination
                    current={pagination.current}
                    pageSize={pagination.pageSize}
                    total={pagination.total}
                    onChange={handlePageChange}
                    showSizeChanger
                    showTotal={(total) => `共 ${total} 个分片`}
                  />
                </div>
              )}
            </>
          ) : (
            <Empty
              description={
                document?.status === 'processing'
                  ? '文档正在处理中，请稍后再试'
                  : searchQuery
                  ? '未找到匹配的分片'
                  : '暂无分片数据'
              }
              className={styles.empty}
            />
          )}
        </Spin>
      </Drawer>

      {/* 编辑分片弹窗 */}
      <Modal
        title="编辑分片"
        open={isEditModalOpen}
        onCancel={() => {
          setIsEditModalOpen(false)
          setEditingChunk(null)
          editForm.resetFields()
        }}
        onOk={() => editForm.submit()}
        width={700}
      >
        <Form form={editForm} layout="vertical" onFinish={handleSaveEdit}>
          <Form.Item
            name="content"
            label="分片内容"
            rules={[
              { required: true, message: '请输入分片内容' },
              { max: 10000, message: '内容长度不能超过10000字符' },
            ]}
          >
            <TextArea
              rows={10}
              placeholder="请输入分片内容..."
              showCount
              maxLength={10000}
            />
          </Form.Item>
          <Form.Item
            name="keywords"
            label="关键词"
            extra="多个关键词用逗号分隔，最多不超过10个"
          >
            <Input placeholder="输入关键词，如：Python, Flask, Web开发" />
          </Form.Item>
        </Form>
      </Modal>

      {/* 添加分片弹窗 */}
      <Modal
        title="添加分片"
        open={isAddModalOpen}
        onCancel={() => {
          setIsAddModalOpen(false)
          addForm.resetFields()
        }}
        onOk={() => addForm.submit()}
        width={700}
      >
        <Form form={addForm} layout="vertical" onFinish={handleAdd}>
          <Form.Item
            name="content"
            label="分片内容"
            rules={[
              { required: true, message: '请输入分片内容' },
              { max: 10000, message: '内容长度不能超过10000字符' },
            ]}
          >
            <TextArea
              rows={10}
              placeholder="请输入分片内容..."
              showCount
              maxLength={10000}
            />
          </Form.Item>
          <Form.Item
            name="keywords"
            label="关键词"
            extra="多个关键词用逗号分隔，最多不超过10个"
          >
            <Input placeholder="输入关键词，如：Python, Flask, Web开发" />
          </Form.Item>
        </Form>
      </Modal>
    </>
  )
}

export default DocumentChunks
