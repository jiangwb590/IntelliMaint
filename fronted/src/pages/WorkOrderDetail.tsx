import { useState, useEffect, useCallback } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import {
  Card, Descriptions, Tag, Button, Steps, Modal, Input, Form,
  message, Spin, Row, Col, Space, Popconfirm, Result
} from 'antd'
import {
  ArrowLeftOutlined, CheckOutlined, PauseCircleOutlined,
  PlayCircleOutlined, AuditOutlined, CloseCircleOutlined,
  SafetyCertificateOutlined, SendOutlined, UndoOutlined
} from '@ant-design/icons'
import SlaCountdown from '../components/SlaCountdown'
import WorkOrderTimeline from '../components/WorkOrderTimeline'
import PartReservationPanel from '../components/PartReservationPanel'
import VerificationPanel from '../components/VerificationPanel'
import {
  schedulingApi,
  WorkOrder,
  WorkOrderStatus,
  StatusTransition,
  WORK_ORDER_STATUS_LABELS,
  WORK_ORDER_STATUS_COLORS,
  PRIORITY_LABELS,
  PRIORITY_COLORS,
  TASK_TYPE_LABELS
} from '../services/schedulingApi'
import styles from './WorkOrderDetail.module.css'

const { TextArea } = Input

// 各状态可执行的操作映射
function getAvailableActions(status: WorkOrderStatus): ActionConfig[] {
  switch (status) {
    case 'ASSIGNED':
      return [{ key: 'accept', label: '接受工单', icon: <CheckOutlined />, type: 'primary' }]
    case 'ACCEPTED':
      return [{ key: 'start', label: '开始执行', icon: <PlayCircleOutlined />, type: 'primary' }]
    case 'IN_PROGRESS':
      return [
        { key: 'pause-for-parts', label: '等待备件', icon: <PauseCircleOutlined /> },
        { key: 'submit-for-approval', label: '提交审批', icon: <SendOutlined /> },
        { key: 'complete', label: '直接完成', icon: <CheckOutlined />, type: 'primary' },
      ]
    case 'PENDING_PARTS':
      return [{ key: 'resume-from-parts', label: '备件到位恢复', icon: <PlayCircleOutlined />, type: 'primary' }]
    case 'PENDING_APPROVAL':
      return [
        { key: 'approve', label: '审批通过', icon: <CheckOutlined />, type: 'primary' },
        { key: 'reject', label: '审批驳回', icon: <UndoOutlined />, danger: true },
      ]
    case 'COMPLETED':
      return [{ key: 'verify', label: '修后验证', icon: <SafetyCertificateOutlined />, type: 'primary' }]
    default:
      return []
  }
}

interface ActionConfig {
  key: string
  label: string
  icon?: React.ReactNode
  type?: 'primary' | 'default' | 'dashed'
  danger?: boolean
}

const STEPS_CONFIG: { title: string; status: WorkOrderStatus[] }[] = [
  { title: '创建', status: ['CREATED'] },
  { title: '指派', status: ['ASSIGNED'] },
  { title: '接受', status: ['ACCEPTED'] },
  { title: '执行中', status: ['IN_PROGRESS', 'PENDING_PARTS'] },
  { title: '审批', status: ['PENDING_APPROVAL'] },
  { title: '完成', status: ['COMPLETED'] },
  { title: '验证', status: ['VERIFIED'] },
]

function getCurrentStep(status: WorkOrderStatus): number {
  for (let i = 0; i < STEPS_CONFIG.length; i++) {
    if (STEPS_CONFIG[i].status.includes(status)) return i
  }
  if (status === 'CANCELLED') return -1
  return 0
}

export default function WorkOrderDetail() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [workOrder, setWorkOrder] = useState<WorkOrder | null>(null)
  const [transitions, setTransitions] = useState<StatusTransition[]>([])
  const [slaRemaining, setSlaRemaining] = useState<number>(-1)
  const [actionLoading, setActionLoading] = useState<string | null>(null)

  // Modal 状态
  const [reasonModal, setReasonModal] = useState<{ open: boolean; action: string; title: string }>({
    open: false, action: '', title: ''
  })
  const [reasonText, setReasonText] = useState('')
  const [verifyModal, setVerifyModal] = useState(false)
  const [verifyForm] = Form.useForm()

  const fetchDetail = useCallback(async () => {
    if (!id) return
    try {
      setLoading(true)
      const data = await schedulingApi.getWorkOrderDetail(id)
      setWorkOrder(data.workOrder)
      setTransitions(data.transitions || [])
      setSlaRemaining(data.slaRemainingMinutes)
    } catch (e: any) {
      message.error('加载工单详情失败: ' + (e.message || '未知错误'))
    } finally {
      setLoading(false)
    }
  }, [id])

  useEffect(() => {
    fetchDetail()
  }, [fetchDetail])

  const handleAction = async (actionKey: string) => {
    if (!id || !workOrder) return
    setActionLoading(actionKey)
    try {
      switch (actionKey) {
        case 'accept':
          await schedulingApi.acceptWorkOrder(id, {
            technicianId: workOrder.assignedTechnicianId || '',
            technicianName: workOrder.assignedTechnicianName || ''
          })
          message.success('已接受工单')
          break
        case 'start':
          await schedulingApi.startWorkOrder(id)
          message.success('工单已开始执行')
          break
        case 'pause-for-parts':
          setReasonModal({ open: true, action: actionKey, title: '等待备件' })
          return
        case 'resume-from-parts':
          await schedulingApi.resumeFromParts(id)
          message.success('已恢复执行')
          break
        case 'submit-for-approval':
          await schedulingApi.submitForApproval(id)
          message.success('已提交审批')
          break
        case 'complete':
          await schedulingApi.completeWorkOrder(id, { successful: true })
          message.success('工单已完成')
          break
        case 'approve':
          await schedulingApi.approveWorkOrder(id, { successful: true })
          message.success('审批通过')
          break
        case 'reject':
          setReasonModal({ open: true, action: actionKey, title: '审批驳回' })
          return
        case 'verify':
          setVerifyModal(true)
          return
        case 'cancel':
          setReasonModal({ open: true, action: actionKey, title: '取消工单' })
          return
      }
      fetchDetail()
    } catch (e: any) {
      message.error('操作失败: ' + (e.message || '未知错误'))
    } finally {
      setActionLoading(null)
    }
  }

  const handleReasonSubmit = async () => {
    if (!id) return
    setActionLoading(reasonModal.action)
    try {
      switch (reasonModal.action) {
        case 'pause-for-parts':
          await schedulingApi.pauseForParts(id, reasonText || undefined)
          message.success('已暂停等待备件')
          break
        case 'reject':
          await schedulingApi.rejectWorkOrder(id, reasonText || undefined)
          message.success('已驳回')
          break
        case 'cancel':
          await schedulingApi.cancelWorkOrder(id, reasonText || undefined)
          message.success('工单已取消')
          break
      }
      setReasonModal({ open: false, action: '', title: '' })
      setReasonText('')
      fetchDetail()
    } catch (e: any) {
      message.error('操作失败: ' + (e.message || '未知错误'))
    } finally {
      setActionLoading(null)
    }
  }

  const handleVerify = async () => {
    if (!id) return
    try {
      const values = await verifyForm.validateFields()
      setActionLoading('verify')
      await schedulingApi.verifyWorkOrder(id, {
        verifierId: '',
        verifierName: values.verifierName || '系统',
        comments: values.comments || '',
        passed: values.passed
      })
      message.success(values.passed ? '验证通过' : '验证未通过')
      setVerifyModal(false)
      verifyForm.resetFields()
      fetchDetail()
    } catch (e: any) {
      if (e.message) message.error('操作失败: ' + e.message)
    } finally {
      setActionLoading(null)
    }
  }

  if (loading) {
    return <div className={styles.loadingWrap}><Spin size="large" /></div>
  }

  if (!workOrder) {
    return <div className={styles.loadingWrap}><Result status="404" title="工单不存在" /></div>
  }

  const availableActions = getAvailableActions(workOrder.status)
  const canCancel = !['COMPLETED', 'VERIFIED', 'CANCELLED'].includes(workOrder.status)
  const currentStep = getCurrentStep(workOrder.status)
  const statusColor = WORK_ORDER_STATUS_COLORS[workOrder.status]

  return (
    <div className={styles.page}>
      {/* 头部 */}
      <div className={styles.header}>
        <Button icon={<ArrowLeftOutlined />} onClick={() => navigate(-1)}>返回</Button>
        <div className={styles.headerInfo}>
          <h2 className={styles.title}>{workOrder.orderNumber}</h2>
          <Tag color={statusColor}>{WORK_ORDER_STATUS_LABELS[workOrder.status]}</Tag>
          <Tag color={PRIORITY_COLORS[workOrder.priority]}>
            {PRIORITY_LABELS[workOrder.priority]}
          </Tag>
        </div>
        <div className={styles.headerSla}>
          <SlaCountdown
            slaStatus={workOrder.slaStatus}
            slaDueTime={workOrder.slaDueTime}
            slaRemainingMinutes={slaRemaining}
            slaDurationMinutes={workOrder.slaDurationMinutes}
          />
        </div>
      </div>

      {/* 状态步骤条 */}
      <Card className={styles.stepsCard}>
        <Steps
          current={currentStep}
          status={workOrder.status === 'CANCELLED' ? 'error' : 'process'}
          items={STEPS_CONFIG.map((s, i) => ({
            title: s.title,
            status: currentStep === -1 && i === 0 ? 'error' : undefined
          }))}
        />
      </Card>

      <Row gutter={16}>
        {/* 左侧：工单信息 + 操作 */}
        <Col xs={24} lg={16}>
          {/* 基本信息 */}
          <Card title="工单信息" className={styles.infoCard}>
            <Descriptions column={2} bordered size="small">
              <Descriptions.Item label="工单编号">{workOrder.orderNumber}</Descriptions.Item>
              <Descriptions.Item label="工单类型">
                {TASK_TYPE_LABELS[workOrder.type] || workOrder.type}
              </Descriptions.Item>
              <Descriptions.Item label="设备编码">{workOrder.equipmentCode || '-'}</Descriptions.Item>
              <Descriptions.Item label="设备名称">{workOrder.equipmentName || '-'}</Descriptions.Item>
              <Descriptions.Item label="设备位置" span={2}>{workOrder.equipmentLocation || '-'}</Descriptions.Item>
              <Descriptions.Item label="描述" span={2}>{workOrder.description || '-'}</Descriptions.Item>
              <Descriptions.Item label="指派人员">
                {workOrder.assignedTechnicianName || '-'}
              </Descriptions.Item>
              <Descriptions.Item label="关联故障案例">
                {workOrder.faultCaseId ? workOrder.faultCaseId.substring(0, 8) + '...' : '-'}
              </Descriptions.Item>
              <Descriptions.Item label="计划开始">
                {workOrder.plannedStartTime ? new Date(workOrder.plannedStartTime).toLocaleString('zh-CN') : '-'}
              </Descriptions.Item>
              <Descriptions.Item label="计划结束">
                {workOrder.plannedEndTime ? new Date(workOrder.plannedEndTime).toLocaleString('zh-CN') : '-'}
              </Descriptions.Item>
              <Descriptions.Item label="实际开始">
                {workOrder.actualStartTime ? new Date(workOrder.actualStartTime).toLocaleString('zh-CN') : '-'}
              </Descriptions.Item>
              <Descriptions.Item label="实际结束">
                {workOrder.actualEndTime ? new Date(workOrder.actualEndTime).toLocaleString('zh-CN') : '-'}
              </Descriptions.Item>
              <Descriptions.Item label="创建时间">
                {workOrder.createdAt ? new Date(workOrder.createdAt).toLocaleString('zh-CN') : '-'}
              </Descriptions.Item>
              <Descriptions.Item label="完成时间">
                {workOrder.completedAt ? new Date(workOrder.completedAt).toLocaleString('zh-CN') : '-'}
              </Descriptions.Item>
            </Descriptions>
          </Card>

          {/* SLA 详情 */}
          {workOrder.slaStatus && (
            <Card title="SLA 计时" className={styles.slaCard}>
              <Descriptions column={2} size="small">
                <Descriptions.Item label="SLA 时长">
                  {workOrder.slaDurationMinutes ? `${workOrder.slaDurationMinutes} 分钟` : '-'}
                </Descriptions.Item>
                <Descriptions.Item label="SLA 状态">
                  <SlaCountdown
                    slaStatus={workOrder.slaStatus}
                    slaDueTime={workOrder.slaDueTime}
                    slaRemainingMinutes={slaRemaining}
                    slaDurationMinutes={workOrder.slaDurationMinutes}
                  />
                </Descriptions.Item>
                <Descriptions.Item label="到期时间">
                  {workOrder.slaDueTime ? new Date(workOrder.slaDueTime).toLocaleString('zh-CN') : '-'}
                </Descriptions.Item>
                <Descriptions.Item label="暂停累计">
                  {workOrder.slaPausedTotalMinutes ? `${workOrder.slaPausedTotalMinutes} 分钟` : '-'}
                </Descriptions.Item>
              </Descriptions>
            </Card>
          )}

          {/* 验证结果 */}
          {workOrder.verificationResult && (
            <Card title="修后验证结果" className={styles.verifyCard}>
              <VerificationPanel
                verificationResult={workOrder.verificationResult}
                preRepairSnapshot={workOrder.preRepairSnapshot}
              />
            </Card>
          )}

          {/* 备件关联 */}
          <Card title="备件关联" className={styles.partsCard}>
            <PartReservationPanel
              workOrderId={workOrder.id}
              editable={!['COMPLETED', 'VERIFIED', 'CANCELLED'].includes(workOrder.status)}
            />
          </Card>

          {/* 操作区 */}
          {availableActions.length > 0 && (
            <Card title="操作" className={styles.actionsCard}>
              <Space wrap>
                {availableActions.map(action => (
                  <Button
                    key={action.key}
                    type={action.type || 'default'}
                    danger={action.danger}
                    icon={action.icon}
                    loading={actionLoading === action.key}
                    onClick={() => handleAction(action.key)}
                  >
                    {action.label}
                  </Button>
                ))}
                {canCancel && (
                  <Popconfirm title="确定取消此工单？" onConfirm={() => handleAction('cancel')}>
                    <Button danger icon={<CloseCircleOutlined />} loading={actionLoading === 'cancel'}>
                      取消工单
                    </Button>
                  </Popconfirm>
                )}
              </Space>
            </Card>
          )}
        </Col>

        {/* 右侧：状态时间线 */}
        <Col xs={24} lg={8}>
          <Card title="状态变更记录" className={styles.timelineCard}>
            <WorkOrderTimeline transitions={transitions} currentStatus={workOrder.status} />
          </Card>
        </Col>
      </Row>

      {/* 原因弹窗 */}
      <Modal
        title={reasonModal.title}
        open={reasonModal.open}
        onOk={handleReasonSubmit}
        onCancel={() => { setReasonModal({ open: false, action: '', title: '' }); setReasonText('') }}
        confirmLoading={actionLoading === reasonModal.action}
      >
        <TextArea
          rows={3}
          placeholder="请输入原因..."
          value={reasonText}
          onChange={e => setReasonText(e.target.value)}
        />
      </Modal>

      {/* 验证弹窗 */}
      <Modal
        title="修后验证"
        open={verifyModal}
        onOk={handleVerify}
        onCancel={() => { setVerifyModal(false); verifyForm.resetFields() }}
        confirmLoading={actionLoading === 'verify'}
        width={520}
      >
        <Form form={verifyForm} layout="vertical">
          <Form.Item name="verifierName" label="验证人姓名" rules={[{ required: true, message: '请输入验证人' }]}>
            <Input placeholder="验证人姓名" />
          </Form.Item>
          <Form.Item name="comments" label="验证意见">
            <TextArea rows={3} placeholder="验证意见..." />
          </Form.Item>
          <Form.Item name="passed" label="验证结果" rules={[{ required: true, message: '请选择验证结果' }]}>
            <Space>
              <Button type="primary" onClick={() => verifyForm.setFieldValue('passed', true)}>
                验证通过
              </Button>
              <Button danger onClick={() => verifyForm.setFieldValue('passed', false)}>
                验证不通过
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}
