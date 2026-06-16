import React, { useState, useEffect, useRef } from 'react'
import { useLocation } from 'react-router-dom'
import {
  Card,
  Button,
  Row,
  Col,
  Dropdown,
  Modal,
  Form,
  Input,
  message,
  Spin,
  Pagination,
  Tag,
  Table,
  Space,
  Popconfirm,
  Tooltip,
  Badge,
  Divider,
  Alert,
  Upload,
  Select,
} from 'antd'
import {
  PlusOutlined,
  MoreOutlined,
  EditOutlined,
  DeleteOutlined,
  PlayCircleOutlined,
  NodeIndexOutlined,
  HistoryOutlined,
  CloudUploadOutlined,
  RollbackOutlined,
  CheckCircleOutlined,
  FileTextOutlined,
  EyeOutlined,
  ClockCircleOutlined,
  DownloadOutlined,
  UploadOutlined,
  ImportOutlined,
  ExportOutlined,
} from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import type { Workflow, WorkflowExecution } from '@/types'
import { workflowApi, ExecutionLog } from '@/services/workflowApi'
import { useAuthStore } from '@/store/authStore'
import styles from './WorkflowList.module.css'

const { Text, Paragraph } = Typography
import { Typography } from 'antd'

interface WorkflowVersion {
  id: string
  workflowId: string
  versionNumber: number
  description: string
  publishedBy: string
  publishedByName: string
  isCurrent: boolean
  status: string
  createdAt: string
  updatedAt: string
  nodeCount: number
}

const WorkflowList: React.FC = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const [workflows, setWorkflows] = useState<Workflow[]>([])
  const [loading, setLoading] = useState(false)
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false)
  const [form] = Form.useForm()
  const [faultTemplates, setFaultTemplates] = useState<any[]>([])
  const [loadingTemplates, setLoadingTemplates] = useState(false)
  const [pagination, setPagination] = useState({
    current: 1,
    pageSize: 12,
    total: 0,
  })
  
  // 版本管理相关状态
  const [versionModalOpen, setVersionModalOpen] = useState(false)
  const [currentWorkflow, setCurrentWorkflow] = useState<Workflow | null>(null)
  const [versions, setVersions] = useState<WorkflowVersion[]>([])
  const [versionLoading, setVersionLoading] = useState(false)
  const [publishModalOpen, setPublishModalOpen] = useState(false)
  const [publishForm] = Form.useForm()
  
  // 执行历史相关状态
  const [execHistoryModalOpen, setExecHistoryModalOpen] = useState(false)
  const [executions, setExecutions] = useState<WorkflowExecution[]>([])
  const [execLoading, setExecLoading] = useState(false)
  const [execDetailModalOpen, setExecDetailModalOpen] = useState(false)
  const [selectedExecution, setSelectedExecution] = useState<WorkflowExecution | null>(null)
  const [executionLogs, setExecutionLogs] = useState<ExecutionLog[]>([])
  const [logsLoading, setLogsLoading] = useState(false)
  
  // DSL 导入相关状态
  const [importModalOpen, setImportModalOpen] = useState(false)
  const [importFileContent, setImportFileContent] = useState<string | null>(null)
  const [importFileName, setImportFileName] = useState<string>('')
  const [importPreview, setImportPreview] = useState<{ name?: string; description?: string; valid: boolean } | null>(null)
  const [importing, setImporting] = useState(false)
  const fileInputRef = useRef<HTMLInputElement>(null)

  const fetchWorkflows = async (page = 1, size = 12) => {
    console.log('开始加载工作流列表...', { page, size })
    console.log('当前 workspaceId:', useAuthStore.getState().workspaceId)
    setLoading(true)
    try {
      const response = await workflowApi.getWorkflows({ page: page - 1, size })
      console.log('工作流列表响应:', response)
      console.log('响应内容数量:', response?.content?.length)
      setWorkflows(response.content || [])
      setPagination({
        current: response.number + 1,
        pageSize: response.size,
        total: response.totalElements,
      })
    } catch (error) {
      console.error('获取工作流列表失败:', error)
      message.error('获取工作流列表失败')
      // 出错时清空列表
      setWorkflows([])
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    console.log('WorkflowList 组件挂载或路由变化，当前路径:', location.pathname)
    fetchWorkflows()
  }, [location.pathname]) // 当路径变化时重新加载

  const fetchFaultTemplates = async () => {
    setLoadingTemplates(true)
    try {
      const { token, workspaceId } = useAuthStore.getState()
      const response = await fetch('/api/v1/fault-workflow-templates', {
        headers: {
          'Authorization': `Bearer ${token}`,
          'X-Workspace-Id': workspaceId || '',
        },
      })
      const data = await response.json()
      if (data.code === 200) {
        setFaultTemplates(data.data || [])
      }
    } catch (error) {
      console.error('获取故障模板失败:', error)
    } finally {
      setLoadingTemplates(false)
    }
  }

  const handleCreate = async (values: any) => {
    console.log('开始创建工作流，表单值:', values)
    try {
      const nameEn = values.name
        .toLowerCase()
        .replace(/[^\w\s-]/g, '')
        .replace(/\s+/g, '-')
        .replace(/-+/g, '-')
        .replace(/^-|-$/g, '') || 'workflow'

      const data: any = {
        name: values.name,
        description: values.description,
        nameEn: `${nameEn}-${Date.now()}`,
        workspaceId: useAuthStore.getState().workspaceId,
      }

      // 如果选择了模板，直接用已加载的模板数据中的 definition
      if (values.templateId) {
        const selectedTpl = faultTemplates.find((t: any) => t.id === values.templateId)
        if (selectedTpl?.definition) {
          data.definition = selectedTpl.definition
        }
      }

      console.log('准备发送的数据:', data)
      const response = await workflowApi.createWorkflow(data)
      console.log('创建成功，响应:', response)
      message.success('工作流创建成功')
      setIsCreateModalOpen(false)
      form.resetFields()
      navigate(`/workflow-designer/${response.id}`)
    } catch (error) {
      console.error('创建工作流失败，错误:', error)
      message.error('创建工作流失败')
    }
  }

  const handleDelete = (workflow: Workflow) => {
    Modal.confirm({
      title: '确认删除',
      content: `确定要删除工作流 "${workflow.name}" 吗？`,
      okText: '删除',
      okType: 'danger',
      onOk: async () => {
        try {
          await workflowApi.deleteWorkflow(workflow.id)
          message.success('工作流已删除')
          fetchWorkflows()
        } catch (error) {
          message.error('删除工作流失败')
        }
      },
    })
  }

  // 打开版本管理弹窗
  const openVersionModal = async (workflow: Workflow) => {
    setCurrentWorkflow(workflow)
    setVersionModalOpen(true)
    await fetchVersions(workflow.id)
  }

  // 获取版本列表
  const fetchVersions = async (workflowId: string) => {
    setVersionLoading(true)
    try {
      const response = await workflowApi.getVersions(workflowId)
      setVersions(response || [])
    } catch (error) {
      console.error('获取版本列表失败:', error)
      message.error('获取版本列表失败')
      setVersions([])
    } finally {
      setVersionLoading(false)
    }
  }

  // 发布新版本
  const handlePublishVersion = async (values: { description: string }) => {
    if (!currentWorkflow) return
    try {
      await workflowApi.publishVersion(currentWorkflow.id, values.description)
      message.success('版本发布成功')
      setPublishModalOpen(false)
      publishForm.resetFields()
      await fetchVersions(currentWorkflow.id)
      fetchWorkflows(pagination.current, pagination.pageSize)
    } catch (error) {
      message.error('版本发布失败')
    }
  }

  // 回滚到指定版本
  const handleRollback = async (versionNumber: number) => {
    if (!currentWorkflow) return
    try {
      await workflowApi.rollbackToVersion(currentWorkflow.id, versionNumber)
      message.success('回滚成功')
      await fetchVersions(currentWorkflow.id)
      fetchWorkflows(pagination.current, pagination.pageSize)
    } catch (error) {
      message.error('回滚失败')
    }
  }

  // 删除版本
  const handleDeleteVersion = async (versionId: string) => {
    try {
      await workflowApi.deleteVersion(versionId)
      message.success('版本删除成功')
      if (currentWorkflow) {
        await fetchVersions(currentWorkflow.id)
      }
    } catch (error) {
      message.error('删除版本失败')
    }
  }

  // 打开执行历史弹窗
  const openExecHistoryModal = async (workflow: Workflow) => {
    setCurrentWorkflow(workflow)
    setExecHistoryModalOpen(true)
    await fetchExecutions(workflow.id)
  }

  // 获取执行历史
  const fetchExecutions = async (workflowId: string) => {
    setExecLoading(true)
    try {
      const response = await workflowApi.getExecutions(workflowId, { page: 0, size: 20 })
      setExecutions(response?.content || [])
    } catch (error) {
      console.error('获取执行历史失败:', error)
      message.error('获取执行历史失败')
      setExecutions([])
    } finally {
      setExecLoading(false)
    }
  }

  // 查看执行详情
  const viewExecutionDetail = async (executionId: string) => {
    try {
      const detail = await workflowApi.getExecution(executionId)
      setSelectedExecution(detail)
      setExecDetailModalOpen(true)
      
      // 加载执行日志
      setLogsLoading(true)
      try {
        const logs = await workflowApi.getExecutionLogs(executionId)
        setExecutionLogs(logs || [])
      } catch (e) {
        console.error('获取执行日志失败', e)
        setExecutionLogs([])
      } finally {
        setLogsLoading(false)
      }
    } catch (error) {
      message.error('获取执行详情失败')
    }
  }

  // 格式化执行状态
  const formatStatus = (status: string) => {
    const statusMap: Record<string, { text: string; color: string }> = {
      running: { text: '运行中', color: 'processing' },
      completed: { text: '已完成', color: 'success' },
      failed: { text: '失败', color: 'error' },
      cancelled: { text: '已取消', color: 'default' },
    }
    const s = statusMap[status] || { text: status, color: 'default' }
    return <Tag color={s.color}>{s.text}</Tag>
  }

  // 导出工作流为 DSL
  const handleExportDsl = async (workflow: Workflow) => {
    try {
      message.loading({ content: '正在导出...', key: 'export' })
      const response = await workflowApi.exportDsl(workflow.id)
      
      // 创建下载
      const blob = new Blob([response], { type: 'application/json' })
      const url = URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = `${workflow.name}.json`
      document.body.appendChild(a)
      a.click()
      document.body.removeChild(a)
      URL.revokeObjectURL(url)
      
      message.success({ content: '导出成功', key: 'export' })
    } catch (error) {
      message.error({ content: '导出失败', key: 'export' })
    }
  }

  // 处理文件选择
  const handleFileSelect = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0]
    if (!file) return
    
    setImportFileName(file.name)
    const reader = new FileReader()
    reader.onload = async (event) => {
      const content = event.target?.result as string
      setImportFileContent(content)
      
      // 预览 DSL 内容
      try {
        const preview = await workflowApi.validateDsl(content)
        setImportPreview(preview)
      } catch (error) {
        setImportPreview({ name: '', description: '', valid: false })
        message.error('无效的 DSL 文件格式')
      }
    }
    reader.readAsText(file)
  }

  // 确认导入
  const handleConfirmImport = async () => {
    if (!importFileContent) return
    
    setImporting(true)
    try {
      const response = await workflowApi.importDsl(importFileContent)
      message.success('工作流导入成功')
      setImportModalOpen(false)
      resetImportState()
      navigate(`/workflow-designer/${response.id}`)
    } catch (error) {
      message.error('导入失败')
    } finally {
      setImporting(false)
    }
  }

  // 重置导入状态
  const resetImportState = () => {
    setImportFileContent(null)
    setImportFileName('')
    setImportPreview(null)
    if (fileInputRef.current) {
      fileInputRef.current.value = ''
    }
  }

  const getMoreMenu = (workflow: Workflow) => ({
    items: [
      {
        key: 'edit',
        icon: <EditOutlined />,
        label: '编辑',
        onClick: (e: any) => {
          e.domEvent.stopPropagation()
          navigate(`/workflow-designer/${workflow.id}`)
        },
      },
      {
        key: 'run',
        icon: <PlayCircleOutlined />,
        label: '运行',
        onClick: (e: any) => {
          e.domEvent.stopPropagation()
          navigate(`/workflow-designer/${workflow.id}`)
        },
      },
      {
        key: 'export',
        icon: <ExportOutlined />,
        label: '导出 DSL',
        onClick: (e: any) => {
          e.domEvent.stopPropagation()
          handleExportDsl(workflow)
        },
      },
      {
        key: 'publish',
        icon: <CloudUploadOutlined />,
        label: '发布版本',
        onClick: (e: any) => {
          e.domEvent.stopPropagation()
          setCurrentWorkflow(workflow)
          setPublishModalOpen(true)
        },
      },
      {
        key: 'versions',
        icon: <HistoryOutlined />,
        label: '版本管理',
        onClick: (e: any) => {
          e.domEvent.stopPropagation()
          openVersionModal(workflow)
        },
      },
      {
        key: 'history',
        icon: <FileTextOutlined />,
        label: '执行历史',
        onClick: (e: any) => {
          e.domEvent.stopPropagation()
          openExecHistoryModal(workflow)
        },
      },
      {
        type: 'divider' as const,
      },
      {
        key: 'delete',
        icon: <DeleteOutlined />,
        label: '删除',
        danger: true,
        onClick: (e: any) => {
          e.domEvent.stopPropagation()
          handleDelete(workflow)
        },
      },
    ],
  })

  const renderWorkflowCard = (workflow: Workflow) => (
    <Col xs={24} sm={12} md={8} key={workflow.id}>
      <Card
        className={styles.workflowCard}
        hoverable
        onClick={() => navigate(`/workflow-designer/${workflow.id}`)}
      >
        <div className={styles.cardContent}>
          <div className={styles.workflowIconWrapper}>
            <NodeIndexOutlined className={styles.workflowIcon} />
          </div>
          <div className={styles.workflowInfo}>
            <Text className={styles.workflowName} ellipsis={{ tooltip: workflow.name }}>
              {workflow.name}
            </Text>
            <Paragraph className={styles.workflowDesc} ellipsis={{ rows: 2 }}>
              {workflow.description || '暂无描述'}
            </Paragraph>
            <Tag color={workflow.status === 'published' ? 'green' : 'default'}>
              {workflow.status === 'published' ? '已发布' : '草稿'}
            </Tag>
          </div>
        </div>
        <Dropdown
          menu={getMoreMenu(workflow)}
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
        <Typography.Title level={4}>工作流</Typography.Title>
      </div>

      <div className={styles.toolbar}>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          onClick={() => setIsCreateModalOpen(true)}
          className={styles.createBtn}
        >
          创建工作流
        </Button>
        <Button
          icon={<ImportOutlined />}
          onClick={() => setImportModalOpen(true)}
        >
          导入 DSL
        </Button>
      </div>

      <Spin spinning={loading}>
        {workflows.length > 0 ? (
          <>
            <Row gutter={[16, 16]} className={styles.workflowList}>
              {workflows.map(renderWorkflowCard)}
            </Row>
            <div className={styles.pagination}>
              <Pagination
                current={pagination.current}
                pageSize={pagination.pageSize}
                total={pagination.total}
                onChange={(page, size) => fetchWorkflows(page, size || 12)}
                showSizeChanger
                showTotal={(total) => `共 ${total} 个工作流`}
              />
            </div>
          </>
        ) : (
          <div className={styles.empty}>
            <div className={styles.emptyIcon}>
              <NodeIndexOutlined />
            </div>
            <Text className={styles.emptyText}>暂无工作流</Text>
            <Button type="primary" onClick={() => setIsCreateModalOpen(true)}>
              创建工作流
            </Button>
          </div>
        )}
      </Spin>

      <Modal
        title="创建工作流"
        open={isCreateModalOpen}
        onCancel={() => {
          setIsCreateModalOpen(false)
          form.resetFields()
        }}
        onOk={() => fetchFaultTemplates()}
        afterOpenChange={(open) => {
          if (open) fetchFaultTemplates()
        }}
        footer={null}
        width={480}
      >
        <Form form={form} layout="vertical" onFinish={handleCreate}>
          <Form.Item name="templateId" label="从模板创建（可选）">
            <Select
              placeholder="选择故障工作流模板"
              allowClear
              loading={loadingTemplates}
              options={faultTemplates.map(t => ({
                label: `${t.name} (${t.faultType})`,
                value: t.id,
              }))}
            />
          </Form.Item>
          <Form.Item
            name="name"
            label="工作流名称"
            rules={[{ required: true, message: '请输入工作流名称' }]}
          >
            <Input placeholder="请输入工作流名称" maxLength={50} showCount />
          </Form.Item>
          <Form.Item name="description" label="工作流描述">
            <Input.TextArea
              placeholder="描述一下你的工作流是做什么的..."
              rows={4}
              maxLength={500}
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

      {/* 发布版本弹窗 */}
      <Modal
        title="发布新版本"
        open={publishModalOpen}
        onCancel={() => {
          setPublishModalOpen(false)
          publishForm.resetFields()
        }}
        footer={null}
        width={480}
      >
        <Form form={publishForm} layout="vertical" onFinish={handlePublishVersion}>
          <Form.Item
            name="description"
            label="版本说明"
            rules={[{ required: true, message: '请输入版本说明' }]}
          >
            <Input.TextArea
              placeholder="请描述此版本的变更内容..."
              rows={4}
              maxLength={500}
              showCount
            />
          </Form.Item>
          <Form.Item className={styles.formFooter}>
            <Button onClick={() => setPublishModalOpen(false)} style={{ marginRight: 8 }}>
              取消
            </Button>
            <Button type="primary" htmlType="submit">
              发布
            </Button>
          </Form.Item>
        </Form>
      </Modal>

      {/* 版本管理弹窗 */}
      <Modal
        title={
          <Space>
            <HistoryOutlined />
            <span>版本管理 - {currentWorkflow?.name}</span>
          </Space>
        }
        open={versionModalOpen}
        onCancel={() => {
          setVersionModalOpen(false)
          setVersions([])
        }}
        footer={null}
        width={700}
      >
        <Spin spinning={versionLoading}>
          <Table
            dataSource={versions}
            rowKey="id"
            pagination={false}
            size="small"
            columns={[
              {
                title: '版本号',
                dataIndex: 'versionNumber',
                key: 'versionNumber',
                width: 80,
                render: (v: number, record: WorkflowVersion) => (
                  <Space>
                    <span>v{v}</span>
                    {record.isCurrent && (
                      <Tag color="green" icon={<CheckCircleOutlined />}>当前</Tag>
                    )}
                  </Space>
                ),
              },
              {
                title: '版本说明',
                dataIndex: 'description',
                key: 'description',
                ellipsis: true,
              },
              {
                title: '节点数',
                dataIndex: 'nodeCount',
                key: 'nodeCount',
                width: 80,
              },
              {
                title: '发布者',
                dataIndex: 'publishedByName',
                key: 'publishedByName',
                width: 100,
              },
              {
                title: '发布时间',
                dataIndex: 'createdAt',
                key: 'createdAt',
                width: 150,
                render: (date: string) => new Date(date).toLocaleString('zh-CN'),
              },
              {
                title: '操作',
                key: 'action',
                width: 120,
                render: (_: any, record: WorkflowVersion) => (
                  <Space size="small">
                    {!record.isCurrent && (
                      <>
                        <Tooltip title="回滚到此版本">
                          <Button
                            type="link"
                            size="small"
                            icon={<RollbackOutlined />}
                            onClick={() => {
                              Modal.confirm({
                                title: '确认回滚',
                                content: `确定要回滚到版本 v${record.versionNumber} 吗？`,
                                onOk: () => handleRollback(record.versionNumber),
                              })
                            }}
                          >
                            回滚
                          </Button>
                        </Tooltip>
                        <Popconfirm
                          title="确定要删除此版本吗？"
                          onConfirm={() => handleDeleteVersion(record.id)}
                        >
                          <Button type="link" size="small" danger>
                            删除
                          </Button>
                        </Popconfirm>
                      </>
                    )}
                  </Space>
                ),
              },
            ]}
            locale={{ emptyText: '暂无版本记录' }}
          />
        </Spin>
      </Modal>

      {/* 执行历史弹窗 */}
      <Modal
        title={
          <Space>
            <FileTextOutlined />
            <span>执行历史 - {currentWorkflow?.name}</span>
          </Space>
        }
        open={execHistoryModalOpen}
        onCancel={() => {
          setExecHistoryModalOpen(false)
          setExecutions([])
        }}
        footer={null}
        width={900}
      >
        <Spin spinning={execLoading}>
          <Table
            dataSource={executions}
            rowKey="id"
            pagination={false}
            size="small"
            columns={[
              {
                title: '状态',
                dataIndex: 'status',
                key: 'status',
                width: 100,
                render: (status: string) => formatStatus(status),
              },
              {
                title: '触发类型',
                dataIndex: 'triggerType',
                key: 'triggerType',
                width: 80,
                render: (type: string) => type === 'manual' ? '手动' : type,
              },
              {
                title: '开始时间',
                dataIndex: 'startedAt',
                key: 'startedAt',
                width: 160,
                render: (date: string) => date ? new Date(date).toLocaleString('zh-CN') : '-',
              },
              {
                title: '耗时',
                dataIndex: 'durationMs',
                key: 'durationMs',
                width: 100,
                render: (ms: number) => ms ? `${ms}ms` : '-',
              },
              {
                title: '错误信息',
                dataIndex: 'errorMessage',
                key: 'errorMessage',
                ellipsis: true,
                render: (msg: string) => msg ? (
                  <Text type="danger" style={{ fontSize: 12 }}>{msg}</Text>
                ) : '-',
              },
              {
                title: '操作',
                key: 'action',
                width: 80,
                render: (_: any, record: WorkflowExecution) => (
                  <Button
                    type="link"
                    size="small"
                    icon={<EyeOutlined />}
                    onClick={() => viewExecutionDetail(record.id)}
                  >
                    详情
                  </Button>
                ),
              },
            ]}
            locale={{ emptyText: '暂无执行记录' }}
          />
        </Spin>
      </Modal>

      {/* 执行详情弹窗 */}
      <Modal
        title={
          <Space>
            <ClockCircleOutlined />
            <span>执行详情</span>
          </Space>
        }
        open={execDetailModalOpen}
        onCancel={() => {
          setExecDetailModalOpen(false)
          setSelectedExecution(null)
          setExecutionLogs([])
        }}
        footer={null}
        width={900}
      >
        {selectedExecution && (
          <div>
            <Row gutter={[16, 16]}>
              <Col span={12}>
                <Text strong>状态：</Text>
                {formatStatus(selectedExecution.status)}
              </Col>
              <Col span={12}>
                <Text strong>耗时：</Text>
                <Text>{selectedExecution.durationMs || '-'}ms</Text>
              </Col>
              <Col span={12}>
                <Text strong>开始时间：</Text>
                <Text>{selectedExecution.startedAt ? new Date(selectedExecution.startedAt).toLocaleString('zh-CN') : '-'}</Text>
              </Col>
              <Col span={12}>
                <Text strong>结束时间：</Text>
                <Text>{selectedExecution.completedAt ? new Date(selectedExecution.completedAt).toLocaleString('zh-CN') : '-'}</Text>
              </Col>
            </Row>

            <Divider>节点执行日志</Divider>
            <Table
              dataSource={executionLogs}
              rowKey="id"
              size="small"
              pagination={false}
              loading={logsLoading}
              columns={[
                {
                  title: '节点名称',
                  dataIndex: 'nodeName',
                  key: 'nodeName',
                  width: 150,
                },
                {
                  title: '节点类型',
                  dataIndex: 'nodeType',
                  key: 'nodeType',
                  width: 100,
                  render: (type: string) => {
                    const typeMap: Record<string, { text: string; color: string }> = {
                      start: { text: '开始', color: 'green' },
                      end: { text: '结束', color: 'red' },
                      llm: { text: 'LLM', color: 'blue' },
                      code: { text: '代码', color: 'purple' },
                      knowledge: { text: '知识库', color: 'cyan' },
                      condition: { text: '条件', color: 'orange' },
                    }
                    const t = typeMap[type] || { text: type, color: 'default' }
                    return <Tag color={t.color}>{t.text}</Tag>
                  },
                },
                {
                  title: '状态',
                  dataIndex: 'status',
                  key: 'status',
                  width: 80,
                  render: (status: string) => formatStatus(status),
                },
                {
                  title: '耗时',
                  dataIndex: 'durationMs',
                  key: 'durationMs',
                  width: 80,
                  render: (ms: number) => ms ? `${ms}ms` : '-',
                },
                {
                  title: '开始时间',
                  dataIndex: 'startedAt',
                  key: 'startedAt',
                  width: 160,
                  render: (time: string) => time ? new Date(time).toLocaleString('zh-CN') : '-',
                },
                {
                  title: '操作',
                  key: 'action',
                  width: 80,
                  render: (_: any, record: ExecutionLog) => (
                    <Button
                      type="link"
                      size="small"
                      onClick={() => {
                        Modal.info({
                          title: `${record.nodeName} - 执行详情`,
                          width: 700,
                          content: (
                            <div>
                              {record.errorInfo && Object.keys(record.errorInfo).length > 0 && (
                                <>
                                  <Text strong>错误信息：</Text>
                                  <Alert type="error" message={record.errorInfo?.errorMessage || JSON.stringify(record.errorInfo)} style={{ marginBottom: 12 }} />
                                </>
                              )}
                              <Text strong>输入：</Text>
                              <pre style={{ background: '#f5f5f5', padding: 8, borderRadius: 4, maxHeight: 150, overflow: 'auto', fontSize: 12 }}>
                                {record.inputs ? JSON.stringify(record.inputs, null, 2) : '-'}
                              </pre>
                              <Text strong>输出：</Text>
                              <pre style={{ background: '#f5f5f5', padding: 8, borderRadius: 4, maxHeight: 150, overflow: 'auto', fontSize: 12 }}>
                                {record.outputs ? JSON.stringify(record.outputs, null, 2) : '-'}
                              </pre>
                            </div>
                          ),
                        })
                      }}
                    >
                      详情
                    </Button>
                  ),
                },
              ]}
              locale={{ emptyText: '暂无执行日志' }}
            />

            {selectedExecution.errorMessage && (
              <>
                <Divider>错误信息</Divider>
                <Alert type="error" message={selectedExecution.errorMessage} />
              </>
            )}
          </div>
        )}
      </Modal>

      {/* DSL 导入弹窗 */}
      <Modal
        title={
          <Space>
            <ImportOutlined />
            <span>导入工作流 DSL</span>
          </Space>
        }
        open={importModalOpen}
        onCancel={() => {
          setImportModalOpen(false)
          resetImportState()
        }}
        footer={null}
        width={600}
      >
        <div style={{ marginBottom: 16 }}>
          <input
            type="file"
            accept=".json"
            ref={fileInputRef}
            style={{ display: 'none' }}
            onChange={handleFileSelect}
          />
          <Button
            icon={<UploadOutlined />}
            onClick={() => fileInputRef.current?.click()}
          >
            选择 DSL 文件
          </Button>
          {importFileName && (
            <Text style={{ marginLeft: 12 }}>{importFileName}</Text>
          )}
        </div>

        {importPreview && (
          <div style={{ marginTop: 16 }}>
            {importPreview.valid ? (
              <Alert
                type="success"
                message="DSL 格式有效"
                description={
                  <div>
                    <p><strong>工作流名称：</strong>{importPreview.name || '未命名'}</p>
                    <p><strong>描述：</strong>{importPreview.description || '无描述'}</p>
                  </div>
                }
                showIcon
              />
            ) : (
              <Alert
                type="error"
                message="无效的 DSL 格式"
                description="请确保文件是有效的智维通工作流 DSL JSON 格式"
                showIcon
              />
            )}

            <div style={{ marginTop: 16, textAlign: 'right' }}>
              <Button
                style={{ marginRight: 8 }}
                onClick={() => {
                  setImportModalOpen(false)
                  resetImportState()
                }}
              >
                取消
              </Button>
              <Button
                type="primary"
                disabled={!importPreview?.valid}
                loading={importing}
                onClick={handleConfirmImport}
              >
                确认导入
              </Button>
            </div>
          </div>
        )}

        {!importFileContent && (
          <Alert
            type="info"
                          message="支持导入智维通工作流 DSL 格式的 JSON 文件"            style={{ marginTop: 16 }}
          />
        )}
      </Modal>
    </div>
  )
}

export default WorkflowList
