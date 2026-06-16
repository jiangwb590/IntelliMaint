import React, { useState, useEffect } from 'react'
import {
  Card,
  Row,
  Col,
  Tag,
  Input,
  Tabs,
  Pagination,
  Spin,
  Empty,
  Button,
  Modal,
  Form,
  InputNumber,
  message,
  Space,
  Tooltip,
} from 'antd'
import {
  SearchOutlined,
  StarOutlined,
  DownloadOutlined,
  PlusOutlined,
  LikeOutlined,
  EyeOutlined,
} from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import { workflowApi } from '@/services/workflowApi'
import { useAuthStore } from '@/store/authStore'
import styles from './WorkflowTemplates.module.css'

const { Search } = Input

interface WorkflowTemplate {
  id: string
  name: string
  description: string
  icon: string
  category: string
  tags: string[]
  nodeCount: number
  useCount: number
  likeCount: number
  createdBy: string
  createdByName: string
  createdAt: string
}

const categoryList = [
  { key: '', label: '全部' },
  { key: 'productivity', label: '效率工具' },
  { key: 'data', label: '数据分析' },
  { key: 'ai', label: 'AI 能力' },
  { key: 'integration', label: '系统集成' },
  { key: 'fault', label: '故障处理' },
  { key: 'custom', label: '自定义' },
]

const categoryColors: Record<string, string> = {
  productivity: 'blue',
  data: 'green',
  ai: 'purple',
  integration: 'orange',
  fault: 'red',
  custom: 'default',
}

const WorkflowTemplates: React.FC = () => {
  const navigate = useNavigate()
  const [templates, setTemplates] = useState<WorkflowTemplate[]>([])
  const [hotTemplates, setHotTemplates] = useState<WorkflowTemplate[]>([])
  const [loading, setLoading] = useState(false)
  const [category, setCategory] = useState('')
  const [keyword, setKeyword] = useState('')
  const [pagination, setPagination] = useState({
    current: 1,
    pageSize: 12,
    total: 0,
  })
  const [createModalOpen, setCreateModalOpen] = useState(false)
  const [selectedTemplate, setSelectedTemplate] = useState<WorkflowTemplate | null>(null)
  const [createForm] = Form.useForm()

  const fetchTemplates = async (page = 1, cat = category, kw = keyword) => {
    setLoading(true)
    try {
      // 如果是故障处理分类，从故障工作流模板接口获取
      if (cat === 'fault') {
        const response = await fetch(`/api/v1/fault-workflow-templates`, {
          headers: {
            'Authorization': `Bearer ${localStorage.getItem('token')}`,
          },
        })
        const data = await response.json()
        if (data.code === 200) {
          const faultTemplates = (data.data || []).map((t: any) => ({
            id: t.id,
            name: t.name,
            description: t.description || '故障处理工作流',
            icon: '🔧',
            category: 'fault',
            tags: [t.faultType, t.severity].filter(Boolean),
            nodeCount: 0,
            useCount: 0,
            likeCount: 0,
            createdBy: '',
            createdByName: '系统',
            createdAt: t.createdAt,
          }))
          setTemplates(faultTemplates)
          setPagination({
            current: 1,
            pageSize: 12,
            total: faultTemplates.length,
          })
        }
      } else {
        const response = await fetch(`/api/v1/workflow-templates?category=${cat}&keyword=${kw}&page=${page - 1}&size=12`, {
          headers: {
            'Authorization': `Bearer ${localStorage.getItem('token')}`,
          },
        })
        const data = await response.json()
        if (data.success) {
          setTemplates(data.data.content || [])
          setPagination({
            current: data.data.number + 1,
            pageSize: data.data.size,
            total: data.data.totalElements,
          })
        }
      }
    } catch (error) {
      console.error('获取模板列表失败', error)
    } finally {
      setLoading(false)
    }
  }

  const fetchHotTemplates = async () => {
    try {
      const response = await fetch('/api/v1/workflow-templates/hot?limit=6', {
        headers: {
          'Authorization': `Bearer ${localStorage.getItem('token')}`,
        },
      })
      const data = await response.json()
      if (data.success) {
        setHotTemplates(data.data || [])
      }
    } catch (error) {
      console.error('获取热门模板失败', error)
    }
  }

  useEffect(() => {
    fetchTemplates()
    fetchHotTemplates()
  }, [])

  const handleCategoryChange = (key: string) => {
    setCategory(key)
    fetchTemplates(1, key, keyword)
  }

  const handleSearch = (value: string) => {
    setKeyword(value)
    fetchTemplates(1, category, value)
  }

  const handleUseTemplate = (template: WorkflowTemplate) => {
    setSelectedTemplate(template)
    createForm.setFieldsValue({ name: template.name + ' (副本)' })
    setCreateModalOpen(true)
  }

  const handleCreateFromTemplate = async (values: { name: string }) => {
    if (!selectedTemplate) return
    
    try {
      const response = await fetch(`/api/v1/workflow-templates/${selectedTemplate.id}/create-workflow?name=${encodeURIComponent(values.name)}`, {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${localStorage.getItem('token')}`,
          'X-User-Id': useAuthStore.getState().user?.id || '',
        },
      })
      const data = await response.json()
      if (data.success) {
        message.success('工作流创建成功')
        setCreateModalOpen(false)
        navigate(`/workflow-designer/${data.data}`)
      }
    } catch (error) {
      message.error('创建工作流失败')
    }
  }

  const renderTemplateCard = (template: WorkflowTemplate, isHot = false) => (
    <Col xs={24} sm={12} md={8} lg={6} key={template.id}>
      <Card
        className={styles.templateCard}
        hoverable
        onClick={() => handleUseTemplate(template)}
      >
        <div className={styles.cardHeader}>
          <div className={styles.templateIcon}>
            {template.icon ? (
              <img src={template.icon} alt={template.name} />
            ) : (
              <div className={styles.defaultIcon}>
                <StarOutlined />
              </div>
            )}
          </div>
          <Tag color={categoryColors[template.category] || 'default'}>
            {categoryList.find(c => c.key === template.category)?.label || template.category}
          </Tag>
        </div>
        <h4 className={styles.templateName}>{template.name}</h4>
        <p className={styles.templateDesc}>{template.description || '暂无描述'}</p>
        <div className={styles.templateMeta}>
          <span><StarOutlined /> {template.nodeCount || 0} 节点</span>
          <span><DownloadOutlined /> {template.useCount || 0}</span>
          <span><LikeOutlined /> {template.likeCount || 0}</span>
        </div>
        {isHot && <Tag className={styles.hotTag} color="red">热门</Tag>}
      </Card>
    </Col>
  )

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <h2>工作流模板市场</h2>
        <Search
          placeholder="搜索模板..."
          allowClear
          onSearch={handleSearch}
          style={{ width: 300 }}
          prefix={<SearchOutlined />}
        />
      </div>

      {/* 热门模板 */}
      {hotTemplates.length > 0 && (
        <div className={styles.hotSection}>
          <h3><StarOutlined /> 热门模板</h3>
          <Row gutter={[16, 16]}>
            {hotTemplates.map(t => renderTemplateCard(t, true))}
          </Row>
        </div>
      )}

      {/* 分类标签 */}
      <div className={styles.categoryTabs}>
        <Tabs
          activeKey={category}
          onChange={handleCategoryChange}
          items={categoryList.map(c => ({ key: c.key, label: c.label }))}
        />
      </div>

      {/* 模板列表 */}
      <Spin spinning={loading}>
        {templates.length > 0 ? (
          <>
            <Row gutter={[16, 16]} className={styles.templateList}>
              {templates.map(t => renderTemplateCard(t))}
            </Row>
            <div className={styles.pagination}>
              <Pagination
                current={pagination.current}
                pageSize={pagination.pageSize}
                total={pagination.total}
                onChange={(page) => fetchTemplates(page, category, keyword)}
                showTotal={(total) => `共 ${total} 个模板`}
              />
            </div>
          </>
        ) : (
          <Empty description="暂无模板" />
        )}
      </Spin>

      {/* 创建工作流弹窗 */}
      <Modal
        title="使用模板创建工作流"
        open={createModalOpen}
        onCancel={() => setCreateModalOpen(false)}
        footer={null}
      >
        <Form form={createForm} layout="vertical" onFinish={handleCreateFromTemplate}>
          <Form.Item
            name="name"
            label="工作流名称"
            rules={[{ required: true, message: '请输入工作流名称' }]}
          >
            <Input placeholder="请输入工作流名称" />
          </Form.Item>
          {selectedTemplate && (
            <div className={styles.templatePreview}>
              <p><strong>模板：</strong>{selectedTemplate.name}</p>
              <p><strong>节点数：</strong>{selectedTemplate.nodeCount}</p>
              <p><strong>描述：</strong>{selectedTemplate.description}</p>
            </div>
          )}
          <Form.Item>
            <Space>
              <Button onClick={() => setCreateModalOpen(false)}>取消</Button>
              <Button type="primary" htmlType="submit">
                创建工作流
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}

export default WorkflowTemplates
