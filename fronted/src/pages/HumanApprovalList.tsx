import React, { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  Card,
  Table,
  Button,
  Tag,
  Space,
  Modal,
  Form,
  Input,
  message,
  Tooltip,
  Badge,
  Descriptions,
  Empty,
  Spin,
  Typography,
  Radio,
  Checkbox,
  Divider,
} from 'antd'
import {
  CheckOutlined,
  CloseOutlined,
  EditOutlined,
  EyeOutlined,
  ReloadOutlined,
  ClockCircleOutlined,
  UserOutlined,
  ApartmentOutlined,
  SplitCellsOutlined,
  QuestionCircleOutlined,
} from '@ant-design/icons'
import type { HumanApproval } from '../types'
import { humanApprovalApi } from '../api/humanApproval'
import styles from './HumanApprovalList.module.css'

const { Title, Text } = Typography

/** 四种审批决策 */
type ApprovalDecision = 'APPROVE' | 'PARTIAL' | 'REQUEST_INFO' | 'REJECT'

const DECISION_OPTIONS = [
  {
    value: 'APPROVE' as ApprovalDecision,
    label: '批准',
    description: '批准全部步骤自动执行',
    color: '#52c41a',
  },
  {
    value: 'PARTIAL' as ApprovalDecision,
    label: '部分批准',
    description: '选择批准部分步骤，其余需现场确认',
    color: '#1677ff',
  },
  {
    value: 'REQUEST_INFO' as ApprovalDecision,
    label: '要求补充信息',
    description: '要求申请方提供更多信息',
    color: '#fa8c16',
  },
  {
    value: 'REJECT' as ApprovalDecision,
    label: '驳回',
    description: '驳回并返回重新诊断',
    color: '#ff4d4f',
  },
]

const HumanApprovalList: React.FC = () => {
  const navigate = useNavigate()
  const [approvals, setApprovals] = useState<HumanApproval[]>([])
  const [loading, setLoading] = useState(true)
  const [pagination, setPagination] = useState({ current: 1, pageSize: 10, total: 0 })
  const [selectedApproval, setSelectedApproval] = useState<HumanApproval | null>(null)
  const [detailVisible, setDetailVisible] = useState(false)
  const [actionVisible, setActionVisible] = useState(false)
  const [actionType, setActionType] = useState<'approve' | 'reject' | 'edit'>('approve')
  const [submitting, setSubmitting] = useState(false)
  const [form] = Form.useForm()

  // 四选项审批决策状态
  const [decision, setDecision] = useState<ApprovalDecision>('APPROVE')
  const [approvedSteps, setApprovedSteps] = useState<string[]>([])
  const [flaggedSteps, setFlaggedSteps] = useState<string[]>([])

  // 加载审批列表
  const loadApprovals = async () => {
    setLoading(true)
    try {
      const response = await humanApprovalApi.getPendingApprovals(pagination.current - 1, pagination.pageSize)
      console.log('审批列表响应:', response)
      // 响应拦截器已解包，response 就是 data.data
      if (response) {
        setApprovals(response.content || [])
        setPagination(prev => ({ ...prev, total: response.totalElements || 0 }))
      }
    } catch (error) {
      console.error('加载审批列表失败:', error)
      message.error('加载审批列表失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadApprovals()
  }, [pagination.current, pagination.pageSize])

  // 审批通过
  const handleApprove = async () => {
    if (!selectedApproval) return

    // PARTIAL 时校验步骤选择
    if (decision === 'PARTIAL' && approvedSteps.length === 0) {
      message.warning('部分批准时至少需要选择一个批准步骤')
      return
    }
    // REQUEST_INFO 时校验备注
    if (decision === 'REQUEST_INFO' && !form.getFieldValue('requestInfoDetail')?.trim()) {
      message.warning('请填写需要补充的信息内容')
      return
    }

    setSubmitting(true)
    try {
      const comment = form.getFieldValue('comment')
      const requestInfoDetail = form.getFieldValue('requestInfoDetail')

      const approvalComment = decision === 'REQUEST_INFO'
        ? `[要求补充信息] ${requestInfoDetail || ''}${comment ? ' / ' + comment : ''}`
        : comment

      if (decision === 'REJECT') {
        await humanApprovalApi.reject(selectedApproval.id, {
          comment: approvalComment,
        })
        message.success('已驳回，将返回重新诊断')
      } else {
        await humanApprovalApi.approve(selectedApproval.id, {
          comment: approvalComment,
          modifiedData: {
            decision,
            ...(decision === 'PARTIAL' ? { approvedSteps, flaggedSteps } : {}),
            ...(decision === 'REQUEST_INFO' ? { requestInfoDetail } : {}),
          },
        })
        const decisionLabel = DECISION_OPTIONS.find(o => o.value === decision)?.label ?? decision
        message.success(`审批完成：${decisionLabel}`)
      }

      setActionVisible(false)
      loadApprovals()
    } catch (error) {
      message.error('操作失败')
    } finally {
      setSubmitting(false)
    }
  }

  // 审批拒绝
  const handleReject = async () => {
    if (!selectedApproval) return
    setSubmitting(true)
    try {
      await humanApprovalApi.reject(selectedApproval.id, {
        comment: form.getFieldValue('comment')
      })
      message.success('已拒绝')
      setActionVisible(false)
      loadApprovals()
    } catch (error) {
      message.error('操作失败')
    } finally {
      setSubmitting(false)
    }
  }

  // 编辑后继续
  const handleEdit = async () => {
    if (!selectedApproval) return
    setSubmitting(true)
    try {
      const resultDataStr = form.getFieldValue('resultData')
      await humanApprovalApi.edit(selectedApproval.id, {
        comment: form.getFieldValue('comment'),
        editedData: resultDataStr ? JSON.parse(resultDataStr) : {}
      })
      message.success('已提交修改')
      setActionVisible(false)
      loadApprovals()
    } catch (error) {
      message.error('操作失败')
    } finally {
      setSubmitting(false)
    }
  }

  // 获取状态标签
  const getStatusTag = (status: string) => {
    const statusMap: Record<string, { color: string; text: string }> = {
      pending: { color: 'warning', text: '待处理' },
      approved: { color: 'success', text: '已通过' },
      rejected: { color: 'error', text: '已拒绝' },
      edited: { color: 'processing', text: '已编辑' }
    }
    const config = statusMap[status] || { color: 'default', text: status }
    return <Tag color={config.color}>{config.text}</Tag>
  }

  // 获取类型标签
  const getTypeTag = (type: string) => {
    const typeMap: Record<string, { color: string; text: string }> = {
      approval: { color: 'blue', text: '审批确认' },
      form: { color: 'green', text: '表单填写' },
      choice: { color: 'purple', text: '选择分支' }
    }
    const config = typeMap[type] || { color: 'default', text: type }
    return <Tag color={config.color}>{config.text}</Tag>
  }

  // 表格列定义
  const columns = [
    {
      title: '标题',
      dataIndex: 'title',
      key: 'title',
      width: 200,
      render: (text: string) => <Text strong>{text}</Text>
    },
    {
      title: '类型',
      dataIndex: 'approvalType',
      key: 'approvalType',
      width: 100,
      render: (type: string) => getTypeTag(type)
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 100,
      render: (status: string) => getStatusTag(status)
    },
    {
      title: '工作流',
      dataIndex: 'workflowId',
      key: 'workflowId',
      width: 150,
      render: (id: string) => (
        <Tooltip title={id}>
          <Text copyable={{ text: id }} style={{ maxWidth: 120 }} ellipsis>
            {id?.slice(0, 8)}...
          </Text>
        </Tooltip>
      )
    },
    {
      title: '创建时间',
      dataIndex: 'createdAt',
      key: 'createdAt',
      width: 180,
      render: (time: string) => time ? new Date(time).toLocaleString() : '-'
    },
    {
      title: '操作',
      key: 'action',
      width: 200,
      render: (_: any, record: HumanApproval) => (
        <Space size="small">
          <Tooltip title="查看详情">
            <Button 
              type="text" 
              icon={<EyeOutlined />} 
              onClick={() => {
                setSelectedApproval(record)
                setDetailVisible(true)
              }}
            />
          </Tooltip>
          {record.status === 'pending' && (
            <>
              <Tooltip title="通过">
                <Button
                  type="text"
                  icon={<CheckOutlined />}
                  style={{ color: '#52c41a' }}
                  onClick={() => {
                    setSelectedApproval(record)
                    setActionType('approve')
                    setDecision('APPROVE')
                    setApprovedSteps([])
                    setFlaggedSteps([])
                    setActionVisible(true)
                    form.resetFields()
                  }}
                />
              </Tooltip>
              <Tooltip title="拒绝">
                <Button
                  type="text"
                  icon={<CloseOutlined />}
                  style={{ color: '#ff4d4f' }}
                  onClick={() => {
                    setSelectedApproval(record)
                    setActionType('approve')
                    setDecision('REJECT')
                    setApprovedSteps([])
                    setFlaggedSteps([])
                    setActionVisible(true)
                    form.resetFields()
                  }}
                />
              </Tooltip>
              {record.approvalType === 'form' && (
                <Tooltip title="编辑">
                  <Button
                    type="text"
                    icon={<EditOutlined />}
                    onClick={() => {
                      setSelectedApproval(record)
                      setActionType('edit')
                      setActionVisible(true)
                      form.resetFields()
                    }}
                  />
                </Tooltip>
              )}
            </>
          )}
        </Space>
      )
    }
  ]

  return (
    <div className={styles.container}>
      <Card
        title={
          <Space>
            <ApartmentOutlined />
            <Title level={4} style={{ margin: 0 }}>人工审批</Title>
          </Space>
        }
        extra={
          <Space>
            <Badge count={approvals.filter(a => a.status === 'pending').length}>
              <Tag color="orange">待处理</Tag>
            </Badge>
            <Button icon={<ReloadOutlined />} onClick={loadApprovals}>刷新</Button>
          </Space>
        }
      >
        <Spin spinning={loading}>
          {approvals.length === 0 ? (
            <Empty description="暂无待审批任务" />
          ) : (
            <Table
              columns={columns}
              dataSource={approvals}
              rowKey="id"
              pagination={{
                ...pagination,
                showSizeChanger: true,
                showQuickJumper: true,
                showTotal: (total) => `共 ${total} 条记录`,
                onChange: (page, pageSize) => setPagination({ ...pagination, current: page, pageSize })
              }}
            />
          )}
        </Spin>
      </Card>

      {/* 详情弹窗 */}
      <Modal
        title="审批详情"
        open={detailVisible}
        onCancel={() => setDetailVisible(false)}
        footer={[
          <Button key="close" onClick={() => setDetailVisible(false)}>
            关闭
          </Button>
        ]}
        width={600}
      >
        {selectedApproval && (
          <Descriptions column={2} bordered size="small">
            <Descriptions.Item label="标题" span={2}>{selectedApproval.title}</Descriptions.Item>
            <Descriptions.Item label="类型">{getTypeTag(selectedApproval.approvalType)}</Descriptions.Item>
            <Descriptions.Item label="状态">{getStatusTag(selectedApproval.status)}</Descriptions.Item>
            <Descriptions.Item label="描述" span={2}>{selectedApproval.description || '-'}</Descriptions.Item>
            <Descriptions.Item label="节点名称">{selectedApproval.nodeName}</Descriptions.Item>
            <Descriptions.Item label="超时时间">{selectedApproval.timeoutMinutes ? `${selectedApproval.timeoutMinutes}分钟` : '-'}</Descriptions.Item>
            <Descriptions.Item label="创建时间" span={2}>
              {selectedApproval.createdAt ? new Date(selectedApproval.createdAt).toLocaleString() : '-'}
            </Descriptions.Item>
            {selectedApproval.pendingData && (
              <Descriptions.Item label="待审批数据" span={2}>
                <pre style={{ margin: 0, maxHeight: 200, overflow: 'auto' }}>
                  {JSON.stringify(selectedApproval.pendingData, null, 2)}
                </pre>
              </Descriptions.Item>
            )}
          </Descriptions>
        )}
      </Modal>

      {/* 操作弹窗 */}
      <Modal
        title={actionType === 'edit' ? '编辑数据' : '审批决策'}
        open={actionVisible}
        onCancel={() => setActionVisible(false)}
        footer={[
          <Button key="cancel" onClick={() => setActionVisible(false)}>取消</Button>,
          <Button
            key="submit"
            type="primary"
            loading={submitting}
            danger={actionType !== 'edit' && decision === 'REJECT'}
            onClick={actionType === 'approve' ? handleApprove : actionType === 'reject' ? handleReject : handleEdit}
          >
            确认
          </Button>
        ]}
        width={560}
      >
        <Form form={form} layout="vertical">
          {actionType !== 'edit' && (
            <>
              {/* 决策选项 */}
              <Form.Item label="审批决策" required style={{ marginBottom: 12 }}>
                <Radio.Group
                  value={decision}
                  onChange={e => {
                    setDecision(e.target.value)
                    setApprovedSteps([])
                    setFlaggedSteps([])
                  }}
                >
                  <Space direction="vertical" size={8}>
                    {DECISION_OPTIONS.map(opt => (
                      <Radio key={opt.value} value={opt.value}>
                        <Space>
                          <Tag color={opt.color} style={{ marginRight: 0 }}>{opt.label}</Tag>
                          <Text type="secondary" style={{ fontSize: 12 }}>{opt.description}</Text>
                        </Space>
                      </Radio>
                    ))}
                  </Space>
                </Radio.Group>
              </Form.Item>

              <Divider style={{ margin: '8px 0' }} />

              {/* PARTIAL：步骤选择器 */}
              {decision === 'PARTIAL' && selectedApproval?.pendingData?.steps && (
                <Form.Item label="选择步骤" style={{ marginBottom: 12 }}>
                  <div style={{ marginBottom: 8 }}>
                    <Text type="secondary" style={{ fontSize: 12 }}>
                      勾选"批准执行"的步骤；未勾选的将标记为"需现场确认"
                    </Text>
                  </div>
                  <Checkbox.Group
                    value={approvedSteps}
                    onChange={vals => {
                      const approved = vals as string[]
                      setApprovedSteps(approved)
                      const allStepIds = (selectedApproval.pendingData?.steps as any[] ?? []).map(
                        (s: any) => String(s.seq ?? s.id ?? s.step)
                      )
                      setFlaggedSteps(allStepIds.filter((id: string) => !approved.includes(id)))
                    }}
                  >
                    <Space direction="vertical" size={6}>
                      {(selectedApproval.pendingData.steps as any[]).map((s: any) => {
                        const stepId = String(s.seq ?? s.id ?? s.step)
                        const label = s.action ?? s.text ?? s.title ?? `步骤 ${stepId}`
                        return (
                          <Checkbox key={stepId} value={stepId}>
                            <Space>
                              <span>{label}</span>
                              {s.mandatory && <Tag color="red" style={{ fontSize: 11 }}>关键</Tag>}
                            </Space>
                          </Checkbox>
                        )
                      })}
                    </Space>
                  </Checkbox.Group>
                  {flaggedSteps.length > 0 && (
                    <div style={{ marginTop: 8 }}>
                      <Text type="warning" style={{ fontSize: 12 }}>
                        以下步骤将标记为需现场确认：{flaggedSteps.join(', ')}
                      </Text>
                    </div>
                  )}
                </Form.Item>
              )}

              {/* REQUEST_INFO：补充信息要求输入框 */}
              {decision === 'REQUEST_INFO' && (
                <Form.Item
                  name="requestInfoDetail"
                  label="需要补充的信息"
                  rules={[{ required: true, message: '请填写需要补充的信息内容' }]}
                  style={{ marginBottom: 12 }}
                >
                  <Input.TextArea rows={3} placeholder="请描述需要申请方补充的信息内容" />
                </Form.Item>
              )}
            </>
          )}

          <Form.Item name="comment" label="审批意见">
            <Input.TextArea rows={3} placeholder="请输入审批意见（可选）" />
          </Form.Item>

          {actionType === 'edit' && (
            <Form.Item name="resultData" label="修改数据 (JSON格式)">
              <Input.TextArea rows={5} placeholder='{"key": "value"}' />
            </Form.Item>
          )}
        </Form>
      </Modal>
    </div>
  )
}

export default HumanApprovalList