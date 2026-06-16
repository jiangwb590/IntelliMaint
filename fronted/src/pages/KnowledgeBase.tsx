import React, { useState, useEffect } from 'react'
import { useNavigate, useLocation } from 'react-router-dom'
import {
  Card,
  Typography,
  Button,
  Row,
  Col,
  Dropdown,
  Modal,
  Form,
  Input,
  Upload,
  message,
  Spin,
  Pagination,
  Avatar,
} from 'antd'
import {
  PlusOutlined,
  MoreOutlined,
  EditOutlined,
  DeleteOutlined,
  FileTextOutlined,
  SearchOutlined,
  DatabaseOutlined,
  InboxOutlined,
} from '@ant-design/icons'
import type { UploadFile } from 'antd'
import type { KnowledgeBase } from '@/types'
import { knowledgeApi } from '@/services/knowledgeApi'
import styles from './KnowledgeBase.module.css'

const { Title, Text, Paragraph } = Typography
const { TextArea } = Input
const { Dragger } = Upload

const KnowledgeBasePage: React.FC = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const [knowledgeBases, setKnowledgeBases] = useState<KnowledgeBase[]>([])
  const [loading, setLoading] = useState(false)
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false)
  const [isEditModalOpen, setIsEditModalOpen] = useState(false)
  const [currentKB, setCurrentKB] = useState<KnowledgeBase | null>(null)
  const [form] = Form.useForm()
  const [editForm] = Form.useForm()
  const [fileList, setFileList] = useState<UploadFile[]>([])
  const [editFileList, setEditFileList] = useState<UploadFile[]>([])
  const [pagination, setPagination] = useState({
    current: 1,
    pageSize: 12,
    total: 0,
  })

  // 获取知识库列表
  const fetchKnowledgeBases = async (page = 1, size = 12) => {
    setLoading(true)
    try {
      const response = await knowledgeApi.getKnowledgeBases({
        page: page - 1,
        size,
      })
      setKnowledgeBases(response.content)
      setPagination({
        current: response.number + 1,
        pageSize: response.size,
        total: response.totalElements,
      })
    } catch (error) {
      console.error('Failed to fetch knowledge bases:', error)
      message.error('获取知识库列表失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    fetchKnowledgeBases()
  }, [location.pathname]) // 当路径变化时重新加载

  // 创建知识库
  const handleCreate = async (values: any) => {
    try {
      // 如果有图标文件，先上传图标
      if (fileList.length > 0 && fileList[0].originFileObj) {
        const uploadResult = await knowledgeApi.uploadIcon(fileList[0].originFileObj)
        values.iconUrl = uploadResult.fileUrl
      }
      
      await knowledgeApi.createKnowledgeBase(values)
      message.success('知识库创建成功')
      setIsCreateModalOpen(false)
      form.resetFields()
      setFileList([])
      fetchKnowledgeBases()
    } catch (error) {
      console.error('Failed to create knowledge base:', error)
      message.error('创建知识库失败')
    }
  }

  // 编辑知识库
  const handleEdit = async (values: any) => {
    if (!currentKB) return
    try {
      // 如果有新的图标文件，先上传图标
      if (editFileList.length > 0 && editFileList[0].originFileObj) {
        const uploadResult = await knowledgeApi.uploadIcon(editFileList[0].originFileObj)
        values.iconUrl = uploadResult.fileUrl
      } else if (editFileList.length === 0) {
        // 如果清除了图标，设置为空
        values.iconUrl = null
      }
      
      await knowledgeApi.updateKnowledgeBase(currentKB.id, values)
      message.success('知识库更新成功')
      setIsEditModalOpen(false)
      editForm.resetFields()
      setEditFileList([])
      setCurrentKB(null)
      fetchKnowledgeBases()
    } catch (error) {
      console.error('Failed to update knowledge base:', error)
      message.error('更新知识库失败')
    }
  }

  // 删除知识库
  const handleDelete = async (kb: KnowledgeBase) => {
    Modal.confirm({
      title: '要删除知识库吗?',
      content: `删除知识库后，关联该知识库的应用将无法使用该知识库，所有的提示配置和文档都将被永久删除。`,
      okText: '确认',
      okType: 'danger',
      cancelText: '取消',
      onOk: async () => {
        try {
          await knowledgeApi.deleteKnowledgeBase(kb.id)
          message.success('知识库已删除')
          fetchKnowledgeBases()
        } catch (error) {
          console.error('Failed to delete knowledge base:', error)
          message.error('删除知识库失败')
        }
      },
    })
  }

  // 打开编辑弹窗
  const openEditModal = (kb: KnowledgeBase, e: React.MouseEvent) => {
    e.stopPropagation()
    setCurrentKB(kb)
    editForm.setFieldsValue({
      name: kb.name,
      description: kb.description,
    })
    // 如果有图标，设置文件列表
    if (kb.icon) {
      setEditFileList([{
        uid: '-1',
        name: 'icon.png',
        status: 'done',
        url: kb.icon,
      }])
    } else {
      setEditFileList([])
    }
    setIsEditModalOpen(true)
  }

  // 跳转到知识库详情页
  const goToDetail = (kb: KnowledgeBase) => {
    navigate(`/knowledge-base/${kb.id}`)
  }

  // 更多操作菜单
  const getMoreMenu = (kb: KnowledgeBase) => ({
    items: [
      {
        key: 'edit',
        icon: <EditOutlined />,
        label: '编辑',
        onClick: (e: any) => openEditModal(kb, e.domEvent),
      },
      {
        key: 'delete',
        icon: <DeleteOutlined />,
        label: '删除',
        danger: true,
        onClick: (e: any) => {
          e.domEvent.stopPropagation()
          handleDelete(kb)
        },
      },
    ],
  })

  // 图标上传配置
  const iconUploadProps = {
    accept: 'image/*',
    maxCount: 1,
    fileList,
    beforeUpload: (file: File) => {
      const isImage = file.type.startsWith('image/')
      if (!isImage) {
        message.error('只能上传图片文件!')
        return Upload.LIST_IGNORE
      }
      const isLt2M = file.size / 1024 / 1024 < 2
      if (!isLt2M) {
        message.error('图片大小不能超过2MB!')
        return Upload.LIST_IGNORE
      }
      return false // 阻止自动上传，手动处理
    },
    onChange: ({ fileList: newFileList }: { fileList: UploadFile[] }) => {
      setFileList(newFileList)
    },
    onRemove: () => {
      setFileList([])
      return true
    },
  }

  const editIconUploadProps = {
    accept: 'image/*',
    maxCount: 1,
    fileList: editFileList,
    beforeUpload: (file: File) => {
      const isImage = file.type.startsWith('image/')
      if (!isImage) {
        message.error('只能上传图片文件!')
        return Upload.LIST_IGNORE
      }
      const isLt2M = file.size / 1024 / 1024 < 2
      if (!isLt2M) {
        message.error('图片大小不能超过2MB!')
        return Upload.LIST_IGNORE
      }
      return false
    },
    onChange: ({ fileList: newFileList }: { fileList: UploadFile[] }) => {
      setEditFileList(newFileList)
    },
    onRemove: () => {
      setEditFileList([])
      return true
    },
  }

  // 渲染知识库卡片
  const renderKBCard = (kb: KnowledgeBase) => (
    <Col xs={24} sm={12} md={8} key={kb.id}>
      <Card className={styles.kbCard} hoverable onClick={() => goToDetail(kb)}>
        <div className={styles.cardContent}>
          <div className={`${styles.kbIconWrapper} ${kb.icon ? styles.hasIcon : ''}`}>
            {kb.icon ? (
              <img src={kb.icon} alt={kb.name} className={styles.kbAvatar} />
            ) : (
              <DatabaseOutlined className={styles.kbIcon} />
            )}
          </div>
          <div className={styles.kbInfo}>
            <Text className={styles.kbName} ellipsis={{ tooltip: kb.name }}>
              {kb.name}
            </Text>
            <Paragraph className={styles.kbDesc} ellipsis={{ rows: 2, tooltip: kb.description }}>
              {kb.description || '暂无描述'}
            </Paragraph>
            <div className={styles.kbMeta}>
              <span className={styles.kbMetaItem}>
                <FileTextOutlined /> {kb.documentCount || 0} 文档
              </span>
              <span className={styles.kbMetaItem}>{((kb.totalTokens || 0) / 1000).toFixed(1)}K Tokens</span>
            </div>
          </div>
        </div>
        <Dropdown
          menu={getMoreMenu(kb)}
          placement="bottomRight"
          className={styles.moreBtn}
        >
          <Button type="text" icon={<MoreOutlined />} onClick={(e) => e.stopPropagation()} />
        </Dropdown>
      </Card>
    </Col>
  )

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <Title level={4}>知识库</Title>
      </div>

      <div className={styles.toolbar}>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          onClick={() => setIsCreateModalOpen(true)}
          className={styles.createBtn}
        >
          创建知识库
        </Button>
        <Input.Search
          placeholder="请输入知识库名称"
          className={styles.searchInput}
          prefix={<SearchOutlined />}
        />
      </div>

      <Spin spinning={loading}>
        {knowledgeBases.length > 0 ? (
          <>
            <Row gutter={[16, 16]} className={styles.kbList}>
              {knowledgeBases.map(renderKBCard)}
            </Row>
            <div className={styles.pagination}>
              <Pagination
                current={pagination.current}
                pageSize={pagination.pageSize}
                total={pagination.total}
                onChange={(page, size) => fetchKnowledgeBases(page, size || 12)}
                showSizeChanger
                showTotal={(total) => `共 ${total} 个知识库`}
              />
            </div>
          </>
        ) : (
          <div className={styles.empty}>
            <div className={styles.emptyIcon}>
              <DatabaseOutlined />
            </div>
            <Text className={styles.emptyText}>未找到相关结果</Text>
          </div>
        )}
      </Spin>

      {/* 创建知识库弹窗 */}
      <Modal
        title="创建知识库"
        open={isCreateModalOpen}
        onCancel={() => {
          setIsCreateModalOpen(false)
          form.resetFields()
          setFileList([])
        }}
        footer={null}
        width={480}
      >
        <Form form={form} layout="vertical" onFinish={handleCreate}>
          <Form.Item label="知识库图标">
            <Dragger {...iconUploadProps} className={styles.iconUploader}>
              {fileList.length === 0 ? (
                <>
                  <p className="ant-upload-drag-icon">
                    <InboxOutlined />
                  </p>
                  <p className="ant-upload-text">点击或拖拽上传图标</p>
                  <p className="ant-upload-hint">支持 JPG、PNG 格式，大小不超过 2MB</p>
                </>
              ) : null}
            </Dragger>
          </Form.Item>
          <Form.Item
            name="name"
            label="知识库名称"
            rules={[{ required: true, message: '请输入知识库名称' }]}
          >
            <Input placeholder="知识库名称不能为空" maxLength={100} showCount />
          </Form.Item>
          <Form.Item name="description" label="知识库描述">
            <TextArea placeholder="输入知识库内容的描述..." rows={4} maxLength={2000} showCount />
          </Form.Item>
          <Form.Item className={styles.formFooter}>
            <Button onClick={() => {
              setIsCreateModalOpen(false)
              form.resetFields()
              setFileList([])
            }} style={{ marginRight: 8 }}>
              取消
            </Button>
            <Button type="primary" htmlType="submit">
              保存
            </Button>
          </Form.Item>
        </Form>
      </Modal>

      {/* 编辑知识库弹窗 */}
      <Modal
        title="编辑知识库"
        open={isEditModalOpen}
        onCancel={() => {
          setIsEditModalOpen(false)
          editForm.resetFields()
          setCurrentKB(null)
          setEditFileList([])
        }}
        footer={null}
        width={480}
      >
        <Form form={editForm} layout="vertical" onFinish={handleEdit}>
          <Form.Item label="知识库图标">
            <Dragger {...editIconUploadProps} className={styles.iconUploader}>
              {editFileList.length === 0 ? (
                <>
                  <p className="ant-upload-drag-icon">
                    <InboxOutlined />
                  </p>
                  <p className="ant-upload-text">点击或拖拽上传图标</p>
                  <p className="ant-upload-hint">支持 JPG、PNG 格式，大小不超过 2MB</p>
                </>
              ) : null}
            </Dragger>
          </Form.Item>
          <Form.Item
            name="name"
            label="知识库名称"
            rules={[{ required: true, message: '请输入知识库名称' }]}
          >
            <Input placeholder="知识库名称不能为空" maxLength={100} showCount />
          </Form.Item>
          <Form.Item name="description" label="知识库描述">
            <TextArea placeholder="输入知识库内容的描述..." rows={4} maxLength={2000} showCount />
          </Form.Item>
          <Form.Item className={styles.formFooter}>
            <Button
              onClick={() => {
                setIsEditModalOpen(false)
                editForm.resetFields()
                setCurrentKB(null)
                setEditFileList([])
              }}
              style={{ marginRight: 8 }}
            >
              取消
            </Button>
            <Button type="primary" htmlType="submit">
              保存
            </Button>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )}

export default KnowledgeBasePage
