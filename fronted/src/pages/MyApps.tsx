import React, { useState, useEffect } from 'react'
import {
  Card,
  Button,
  Empty,
  Typography,
  Tabs,
  Row,
  Col,
  Dropdown,
  Modal,
  Form,
  Input,
  Select,
  message,
  Spin,
  Pagination,
  Tag,
  Upload,
  Tooltip,
} from 'antd'
import {
  PlusOutlined,
  MoreOutlined,
  EditOutlined,
  DeleteOutlined,
  CopyOutlined,
  RobotOutlined,
  MessageOutlined,
  NodeIndexOutlined,
  CheckCircleOutlined,
  LineChartOutlined,
  UploadOutlined,
  UserOutlined,
  ClockCircleOutlined,
  AppstoreAddOutlined,
} from '@ant-design/icons'
import { useNavigate, useLocation } from 'react-router-dom'
import type { App } from '@/types'
import { appApi } from '@/services/appApi'
import { useAuthStore } from '@/store/authStore'
import TemplateSelector from '@/components/TemplateSelector'
import type { AppTemplate } from '@/config/appTemplates'
import styles from './MyApps.module.css'

const { Title, Text, Paragraph } = Typography
const { TabPane } = Tabs
const { TextArea } = Input
const { Option } = Select

const MyApps: React.FC = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const user = useAuthStore((state) => state.user)
  const [apps, setApps] = useState<App[]>([])
  const [loading, setLoading] = useState(false)
  const [activeTab, setActiveTab] = useState('all')
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false)
  const [isEditModalOpen, setIsEditModalOpen] = useState(false)
  const [isTemplateSelectorOpen, setIsTemplateSelectorOpen] = useState(false)
  const [currentApp, setCurrentApp] = useState<App | null>(null)
  const [selectedTemplate, setSelectedTemplate] = useState<AppTemplate | null>(null)
  const [form] = Form.useForm()
  const [editForm] = Form.useForm()
  const [iconFile, setIconFile] = useState<File | null>(null)
  const [editIconFile, setEditIconFile] = useState<File | null>(null)
  const [pagination, setPagination] = useState({
    current: 1,
    pageSize: 12,
    total: 0,
  })

  // 获取应用列表
  const fetchApps = async (page = 1, size = 12, mode?: string) => {
    setLoading(true)
    try {
      const params: any = { page: page - 1, size }
      if (mode && mode !== 'all') {
        params.mode = mode
      }
      const response = await appApi.getApps(params)
      if (response) {
        if (Array.isArray(response)) {
          setApps(response)
          setPagination({
            current: 1,
            pageSize: size,
            total: response.length,
          })
        } else if (response.content || response.list) {
          const list = response.content || response.list || []
          const pageNum = response.number !== undefined ? response.number : (response.page || 0)
          setApps(list)
          setPagination({
            current: pageNum + 1,
            pageSize: response.size || size,
            total: response.totalElements || response.total || list.length,
          })
        } else {
          setApps([])
          setPagination({ current: 1, pageSize: size, total: 0 })
        }
      } else {
        setApps([])
        setPagination({ current: 1, pageSize: size, total: 0 })
      }
    } catch (error) {
      console.error('Failed to fetch apps:', error)
      message.error('获取应用列表失败')
      setApps([])
      setPagination({ current: 1, pageSize: size, total: 0 })
    } finally {
      setLoading(false)
    }
  }

  // 切换标签时重置到第一页
  useEffect(() => {
    setPagination(prev => ({ ...prev, current: 1 }))
    fetchApps(1, pagination.pageSize, activeTab)
  }, [activeTab, location.pathname])

  // 创建应用
  const handleCreate = async (values: any) => {
    try {
      const workspaceId = useAuthStore.getState().workspaceId
      if (!workspaceId) {
        message.error('请先选择工作空间')
        return
      }
      
      // 构建应用数据
      const appData: any = {
        ...values,
        workspaceId,
      }
      
      // 如果选择了模板，填充模板配置
      if (selectedTemplate) {
        // 设置系统提示词
        if (selectedTemplate.promptTemplate) {
          appData.metadata = {
            ...appData.metadata,
            systemPrompt: selectedTemplate.promptTemplate,
          }
        }
        
        // 设置默认模型
        if (selectedTemplate.defaultModel) {
          appData.modelConfig = {
            provider: 'dashscope',
            model: selectedTemplate.defaultModel,
            temperature: 0.7,
            topP: 0.9,
            maxTokens: 2048,
          }
        }
        
        // 设置开场白
        appData.openingMessage = `您好！我是${selectedTemplate.name}，有什么可以帮助您的吗？`
        
        // 保存模板ID用于追踪
        appData.templateId = selectedTemplate.id
        appData.templateFeatures = selectedTemplate.features
      }
      
      await appApi.createApp(appData)
      message.success('应用创建成功')
      setIsCreateModalOpen(false)
      setSelectedTemplate(null)
      form.resetFields()
      setIconFile(null)
      fetchApps(pagination.current, pagination.pageSize, activeTab)
    } catch (error) {
      console.error('Failed to create app:', error)
      message.error('创建应用失败')
    }
  }

  // 从模板创建应用
  const handleTemplateSelect = (template: AppTemplate) => {
    setSelectedTemplate(template)
    setIsTemplateSelectorOpen(false)
    // 预填充表单
    form.setFieldsValue({
      name: template.name,
      description: template.description,
      appType: template.id.includes('workflow') ? 'workflow' : 
               template.id.includes('agent') ? 'agent' : 'chat',
      category: template.category,
    })
    setIsCreateModalOpen(true)
  }

  // 打开空白创建
  const handleCreateFromScratch = () => {
    setSelectedTemplate(null)
    form.resetFields()
    setIsCreateModalOpen(true)
  }

  // 编辑应用
  const handleEdit = async (values: any) => {
    if (!currentApp) return
    try {
      // 直接提交appType和category
      await appApi.updateApp(currentApp.id, values)
      message.success('应用更新成功')
      setIsEditModalOpen(false)
      editForm.resetFields()
      setCurrentApp(null)
      setEditIconFile(null)
      fetchApps(pagination.current, pagination.pageSize, activeTab)
    } catch (error) {
      console.error('Failed to update app:', error)
      message.error('更新应用失败')
    }
  }

  // 删除应用
  const handleDelete = async (app: App) => {
    try {
      await appApi.deleteApp(app.id)
      message.success('应用已删除')
      fetchApps(pagination.current, pagination.pageSize, activeTab)
    } catch (error) {
      console.error('Failed to delete app:', error)
      message.error('删除应用失败')
    }
  }

  // 复制应用
  const handleCopy = async (app: App) => {
    try {
      await appApi.copyApp(app.id)
      message.success('应用复制成功')
      fetchApps(pagination.current, pagination.pageSize, activeTab)
    } catch (error) {
      console.error('Failed to copy app:', error)
      message.error('复制应用失败')
    }
  }

  // 打开编辑弹窗
  const openEditModal = (app: App, e?: React.MouseEvent) => {
    if (e) e.stopPropagation()
    setCurrentApp(app)
    editForm.setFieldsValue({
      name: app.name,
      description: app.description,
      appType: app.appType || app.mode || 'chat',  // 应用类型
      category: app.category || 'assistant',  // 业务分类
    })
    setIsEditModalOpen(true)
  }

  // 发布应用
  const handlePublish = async (app: App, isPublic: boolean = false) => {
    try {
      await appApi.updateApp(app.id, { 
        status: 'published',
        isPublic: isPublic 
      })
      message.success(isPublic ? '应用已发布并设为公开' : '应用已发布')
      fetchApps(pagination.current, pagination.pageSize, activeTab)
    } catch (error) {
      console.error('Failed to publish app:', error)
      message.error('发布应用失败')
    }
  }

  // 设置公开/私有
  const handleTogglePublic = async (app: App, isPublic: boolean) => {
    try {
      await appApi.updateApp(app.id, { isPublic })
      message.success(isPublic ? '应用已设为公开，可在应用广场查看' : '应用已设为私有')
      fetchApps(pagination.current, pagination.pageSize, activeTab)
    } catch (error) {
      console.error('Failed to toggle public status:', error)
      message.error('设置失败')
    }
  }

  // 获取应用图标
  const getAppIcon = (app: App) => {
    if (app.iconUrl) {
      return <img src={app.iconUrl} alt={app.name} className={styles.appIconImg} />
    }
    const mode = app.mode || app.category
    switch (mode) {
      case 'workflow':
        return <NodeIndexOutlined className={styles.appIconWorkflow} />
      case 'agent':
        return <RobotOutlined className={styles.appIconAgent} />
      default:
        return <MessageOutlined className={styles.appIconChat} />
    }
  }

  // 获取模型显示名称
  const getModelName = (app: App) => {
    if (app.modelConfig && (app.modelConfig as any).model) {
      return (app.modelConfig as any).model
    }
    return '未配置模型'
  }

  // 格式化时间
  const formatTime = (date: string) => {
    if (!date) return '-'
    const d = new Date(date)
    return `${(d.getMonth() + 1).toString().padStart(2, '0')}-${d.getDate().toString().padStart(2, '0')} ${d.getHours().toString().padStart(2, '0')}:${d.getMinutes().toString().padStart(2, '0')}`
  }

  // 更多操作菜单
  const getMoreMenu = (app: App) => {
    const items: any[] = [
      {
        key: 'analytics',
        icon: <LineChartOutlined />,
        label: '分析',
        onClick: (e: any) => {
          e.domEvent?.stopPropagation()
          navigate(`/app/${app.id}/analytics`)
        },
      },
      {
        key: 'edit',
        icon: <EditOutlined />,
        label: '编辑应用',
        onClick: (e: any) => {
          e.domEvent?.stopPropagation()
          openEditModal(app)
        },
      },
      {
        key: 'copy',
        icon: <CopyOutlined />,
        label: '创建副本',
        onClick: (e: any) => {
          e.domEvent?.stopPropagation()
          handleCopy(app)
        },
      },
    ]

    // 发布相关操作
    if (app.status !== 'published') {
      items.push({
        key: 'publish',
        icon: <CheckCircleOutlined />,
        label: '发布应用',
        onClick: (e: any) => {
          e.domEvent?.stopPropagation()
          handlePublish(app, false)
        },
      })
      items.push({
        key: 'publishPublic',
        icon: <CheckCircleOutlined />,
        label: '发布并公开',
        onClick: (e: any) => {
          e.domEvent?.stopPropagation()
          handlePublish(app, true)
        },
      })
    } else {
      // 已发布的应用可以设置公开/私有
      if (app.isPublic) {
        items.push({
          key: 'private',
          icon: <DeleteOutlined />,
          label: '设为私有',
          onClick: (e: any) => {
            e.domEvent?.stopPropagation()
            handleTogglePublic(app, false)
          },
        })
      } else {
        items.push({
          key: 'public',
          icon: <CheckCircleOutlined />,
          label: '设为公开',
          onClick: (e: any) => {
            e.domEvent?.stopPropagation()
            handleTogglePublic(app, true)
          },
        })
      }
    }

    items.push({ type: 'divider' as const })
    items.push({
      key: 'delete',
      icon: <DeleteOutlined />,
      label: '删除',
      danger: true,
      onClick: (e: any) => {
        e.domEvent?.stopPropagation()
        Modal.confirm({
          title: '确认删除',
          content: `确定要删除应用"${app.name}"吗？删除后无法恢复。`,
          okText: '删除',
          okType: 'danger',
          cancelText: '取消',
          onOk: () => handleDelete(app),
        })
      },
    })

    return { items }
  }

  // 渲染应用卡片
  const renderAppCard = (app: App) => (
    <Col xs={24} sm={12} md={8} key={app.id}>
      <Card
        className={styles.appCard}
        hoverable
        onClick={() => navigate(`/app/${app.id}`)}
      >
        <div className={styles.cardHeader}>
          <div className={styles.appIconWrapper}>{getAppIcon(app)}</div>
          {app.status === 'published' && (
            <Tooltip title="已发布">
              <CheckCircleOutlined className={styles.publishedIcon} />
            </Tooltip>
          )}
        </div>
        <div className={styles.cardBody}>
          <Text className={styles.appName} ellipsis={{ tooltip: app.name }}>
            {app.name}
          </Text>
          <Text className={styles.appModel}>
            {(app.createdByName || user?.name || '未知')} · {getModelName(app)}
          </Text>
          <Paragraph className={styles.appDesc} ellipsis={{ rows: 3, tooltip: app.description }}>
            {app.description || '暂无描述'}
          </Paragraph>
        </div>
        <div className={styles.cardFooter}>
          <div className={styles.authorInfo}>
            <UserOutlined className={styles.authorIcon} />
            <Text className={styles.authorName}>{app.createdByName || user?.name || '未知'}</Text>
          </div>
          <div className={styles.timeInfo}>
            <ClockCircleOutlined className={styles.timeIcon} />
            <Text className={styles.timeText}>最近编辑 {formatTime(app.updatedAt || app.createdAt)}</Text>
          </div>
        </div>
        <Dropdown
          menu={getMoreMenu(app)}
          placement="bottomRight"
          trigger={['click']}
        >
          <Button
            type="text"
            icon={<MoreOutlined />}
            className={styles.moreBtn}
            onClick={(e) => e.stopPropagation()}
          />
        </Dropdown>
      </Card>
    </Col>
  )

  // 图标上传前处理
  const beforeUpload = (file: File) => {
    const isImage = file.type.startsWith('image/')
    if (!isImage) {
      message.error('只能上传图片文件')
      return false
    }
    const isLt2M = file.size / 1024 / 1024 < 2
    if (!isLt2M) {
      message.error('图片大小不能超过 2MB')
      return false
    }
    setIconFile(file)
    return false
  }

  const beforeEditUpload = (file: File) => {
    const isImage = file.type.startsWith('image/')
    if (!isImage) {
      message.error('只能上传图片文件')
      return false
    }
    const isLt2M = file.size / 1024 / 1024 < 2
    if (!isLt2M) {
      message.error('图片大小不能超过 2MB')
      return false
    }
    setEditIconFile(file)
    return false
  }

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <Title level={4}>AI应用</Title>
        <Tabs activeKey={activeTab} onChange={setActiveTab} className={styles.tabs}>
          <TabPane tab="全部" key="all" />
          <TabPane tab="聊天" key="chat" />
          <TabPane tab="工作流" key="workflow" />
          <TabPane tab="智能体" key="agent" />
        </Tabs>
      </div>

      <div className={styles.toolbar}>
        <Button
          type="primary"
          icon={<AppstoreAddOutlined />}
          onClick={() => setIsTemplateSelectorOpen(true)}
          className={styles.createBtn}
        >
          从模板创建
        </Button>
        <Button
          icon={<PlusOutlined />}
          onClick={handleCreateFromScratch}
        >
          空白创建
        </Button>
      </div>

      <Spin spinning={loading}>
        {apps.length > 0 ? (
          <>
            <Row gutter={[16, 16]} className={styles.appList}>
              {apps.map(renderAppCard)}
            </Row>
            <div className={styles.pagination}>
              <Pagination
                current={pagination.current}
                pageSize={pagination.pageSize}
                total={pagination.total}
                onChange={(page, size) => fetchApps(page, size || 12, activeTab)}
                showSizeChanger
                showTotal={(total) => `共 ${total} 个应用`}
              />
            </div>
          </>
        ) : (
          <Empty
            className={styles.empty}
            description="暂无应用"
            image={Empty.PRESENTED_IMAGE_SIMPLE}
          >
            <Button type="primary" onClick={() => setIsCreateModalOpen(true)}>
              创建应用
            </Button>
          </Empty>
        )}
      </Spin>

      {/* 模板选择器 */}
      <TemplateSelector
        visible={isTemplateSelectorOpen}
        onSelect={handleTemplateSelect}
        onCancel={() => setIsTemplateSelectorOpen(false)}
      />

      {/* 创建应用弹窗 */}
      <Modal
        title={selectedTemplate ? `从模板创建: ${selectedTemplate.name}` : '创建AI应用'}
        open={isCreateModalOpen}
        onCancel={() => {
          setIsCreateModalOpen(false)
          setSelectedTemplate(null)
          form.resetFields()
          setIconFile(null)
        }}
        footer={null}
        width={480}
      >
        <Form form={form} layout="vertical" onFinish={handleCreate}>
          <Form.Item label="应用图标">
            <Upload
              beforeUpload={beforeUpload}
              showUploadList={false}
              accept="image/*"
            >
              <div className={styles.iconUpload}>
                {iconFile ? (
                  <img src={URL.createObjectURL(iconFile)} alt="icon" className={styles.iconPreview} />
                ) : (
                  <>
                    <PlusOutlined className={styles.uploadIcon} />
                    <Text className={styles.uploadText}>上传图标</Text>
                  </>
                )}
              </div>
            </Upload>
          </Form.Item>
          <Form.Item
            name="name"
            label="应用名称"
            rules={[{ required: true, message: '请输入应用名称' }]}
          >
            <Input placeholder="应用名称不能为空" maxLength={40} showCount />
          </Form.Item>
          <Form.Item
            name="appType"
            label="应用类型"
            rules={[{ required: true, message: '请选择应用类型' }]}
            initialValue="chat"
          >
            <Select placeholder="选择应用类型">
              <Option value="chat">
                <MessageOutlined /> 聊天应用
              </Option>
              <Option value="workflow">
                <NodeIndexOutlined /> 工作流应用
              </Option>
              <Option value="agent">
                <RobotOutlined /> 智能体应用
              </Option>
            </Select>
          </Form.Item>
          <Form.Item
            name="category"
            label="业务分类"
            rules={[{ required: true, message: '请选择业务分类' }]}
            initialValue="assistant"
          >
            <Select placeholder="选择业务分类">
              <Option value="assistant">助手</Option>
              <Option value="hr">人力资源</Option>
              <Option value="writing">写作</Option>
              <Option value="marketing">营销</Option>
              <Option value="ecommerce">电商</Option>
              <Option value="other">其他</Option>
            </Select>
          </Form.Item>
          <Form.Item name="description" label="应用描述">
            <TextArea
              placeholder="请输入关于该应用的描述信息"
              rows={4}
              maxLength={800}
              showCount
            />
          </Form.Item>
          <Form.Item className={styles.formFooter}>
            <Button onClick={() => setIsCreateModalOpen(false)} style={{ marginRight: 8 }}>
              取消
            </Button>
            <Button type="primary" htmlType="submit">
              创建
            </Button>
          </Form.Item>
        </Form>
      </Modal>

      {/* 编辑应用弹窗 */}
      <Modal
        title="编辑应用"
        open={isEditModalOpen}
        onCancel={() => {
          setIsEditModalOpen(false)
          editForm.resetFields()
          setCurrentApp(null)
          setEditIconFile(null)
        }}
        footer={null}
        width={480}
      >
        <Form form={editForm} layout="vertical" onFinish={handleEdit}>
          <Form.Item label="应用图标">
            <Upload
              beforeUpload={beforeEditUpload}
              showUploadList={false}
              accept="image/*"
            >
              <div className={styles.iconUpload}>
                {editIconFile ? (
                  <img src={URL.createObjectURL(editIconFile)} alt="icon" className={styles.iconPreview} />
                ) : currentApp?.iconUrl ? (
                  <img src={currentApp.iconUrl} alt="icon" className={styles.iconPreview} />
                ) : (
                  <>
                    <PlusOutlined className={styles.uploadIcon} />
                    <Text className={styles.uploadText}>上传图标</Text>
                  </>
                )}
              </div>
            </Upload>
          </Form.Item>
          <Form.Item
            name="name"
            label="应用名称"
            rules={[{ required: true, message: '请输入应用名称' }]}
          >
            <Input placeholder="应用名称不能为空" maxLength={40} showCount />
          </Form.Item>
          <Form.Item
            name="appType"
            label="应用类型"
            rules={[{ required: true, message: '请选择应用类型' }]}
          >
            <Select placeholder="选择应用类型">
              <Option value="chat">聊天应用</Option>
              <Option value="workflow">工作流应用</Option>
              <Option value="agent">智能体应用</Option>
            </Select>
          </Form.Item>
          <Form.Item
            name="category"
            label="业务分类"
            rules={[{ required: true, message: '请选择业务分类' }]}
          >
            <Select placeholder="选择业务分类">
              <Option value="assistant">助手</Option>
              <Option value="hr">人力资源</Option>
              <Option value="writing">写作</Option>
              <Option value="marketing">营销</Option>
              <Option value="ecommerce">电商</Option>
              <Option value="other">其他</Option>
            </Select>
          </Form.Item>
          <Form.Item name="description" label="应用描述">
            <TextArea placeholder="请输入关于该应用的描述信息" rows={4} maxLength={800} showCount />
          </Form.Item>
          <Form.Item className={styles.formFooter}>
            <Button
              onClick={() => {
                setIsEditModalOpen(false)
                editForm.resetFields()
                setCurrentApp(null)
                setEditIconFile(null)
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
  )
}

export default MyApps