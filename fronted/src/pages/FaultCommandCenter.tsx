import React, { useEffect, useMemo, useState } from 'react'
import {
  Button, Card, Col, Collapse, Drawer, Input, List, message, Progress, Row,
  Select, Space, Switch, Tag, Typography, Modal, Form, DatePicker
} from 'antd'
import {
  RobotOutlined, PlusOutlined, SwapOutlined, CheckOutlined, ToolOutlined,
  AuditOutlined, DatabaseOutlined, CheckCircleOutlined, PlayCircleOutlined,
  InfoCircleOutlined, ScheduleOutlined, FileTextOutlined,
} from '@ant-design/icons'
import dayjs from 'dayjs'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { faultCaseApi, FaultCase, FaultActionLog, WorkflowExecutionStatus } from '@/services/faultCaseApi'
import { multiAgentApi } from '@/services/multiAgentApi'
import SopExecutionTracker from '@/components/SopExecutionTracker'
import ReviewForm from '@/components/ReviewForm'
import WorkflowStatusDrawer from '@/components/WorkflowStatusDrawer'
import ConfidenceMeter from '@/components/ConfidenceMeter'
import AgentCallChainViewer from '@/components/AgentCallChainViewer'
import DiagnosisRating from '@/components/DiagnosisRating'
import RcaAnalysisPanel from '@/components/RcaAnalysisPanel'
import { schedulingApi, PRIORITY_LABELS, TASK_TYPE_LABELS } from '@/services/schedulingApi'
import styles from './FaultCommandCenter.module.css'

// ── 审计日志图标映射 ────────────────────────────────────────────
const ICON_MAP: Record<string, React.ReactNode> = {
  'robot': <RobotOutlined />,
  'plus': <PlusOutlined />,
  'swap': <SwapOutlined />,
  'check': <CheckOutlined />,
  'tool': <ToolOutlined />,
  'audit': <AuditOutlined />,
  'database': <DatabaseOutlined />,
  'check-circle': <CheckCircleOutlined />,
  'play-circle': <PlayCircleOutlined />,
  'info': <InfoCircleOutlined />,
}

// ── 智能排序 ────────────────────────────────────────────────────
const RISK_ORDER: Record<string, number> = { HIGH: 0, MEDIUM: 1, LOW: 2 }

function smartSort(cases: FaultCase[]): FaultCase[] {
  return [...cases].sort((a, b) => {
    // 1. 待审批状态优先（workflowExecutionStatus 含 human-approval）
    const aHuman = String(a.workflowExecutionStatus ?? '').toLowerCase().includes('human-approval') ? 0 : 1
    const bHuman = String(b.workflowExecutionStatus ?? '').toLowerCase().includes('human-approval') ? 0 : 1
    if (aHuman !== bHuman) return aHuman - bHuman

    // 2. riskLevel HIGH > MEDIUM > LOW
    const aRisk = RISK_ORDER[a.riskLevel ?? 'LOW'] ?? 2
    const bRisk = RISK_ORDER[b.riskLevel ?? 'LOW'] ?? 2
    if (aRisk !== bRisk) return aRisk - bRisk

    // 3. 有 diagnosisConfidence 的排前，置信度越高越前
    const aConf = a.diagnosisConfidence ?? -1
    const bConf = b.diagnosisConfidence ?? -1
    return bConf - aConf
  })
}

// ── 聚合视图分组 ─────────────────────────────────────────────────
function groupCases(cases: FaultCase[]): Record<string, FaultCase[]> {
  const groups: Record<string, FaultCase[]> = {}
  for (const c of cases) {
    const key = c.title ? c.title.slice(0, 4) : '其他'
    if (!groups[key]) groups[key] = []
    groups[key].push(c)
  }
  return groups
}

function confidenceDot(confidence?: number): string {
  if (confidence === undefined) return '#d9d9d9'
  if (confidence >= 0.7) return '#52c41a'
  if (confidence >= 0.4) return '#faad14'
  return '#ff4d4f'
}

// ── 常量 ─────────────────────────────────────────────────────────
const statusOptions = [
  { label: '待诊断', value: 'PENDING_DIAGNOSIS' },
  { label: '处理中', value: 'IN_PROGRESS' },
  { label: '待验证', value: 'TO_VERIFY' },
  { label: '已闭环', value: 'CLOSED' }
]

const nextTransitions: Record<string, Array<{ label: string; value: 'IN_PROGRESS' | 'TO_VERIFY' | 'CLOSED' }>> = {
  PENDING_DIAGNOSIS: [{ label: '开始处理', value: 'IN_PROGRESS' }],
  IN_PROGRESS: [{ label: '提交验证', value: 'TO_VERIFY' }],
  TO_VERIFY: [
    { label: '回退处理中', value: 'IN_PROGRESS' },
    { label: '闭环完成', value: 'CLOSED' }
  ],
  CLOSED: []
}

const FaultCommandCenter: React.FC = () => {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()

  const [loading, setLoading] = useState(false)
  const [list, setList] = useState<FaultCase[]>([])
  const [activeId, setActiveId] = useState<string | null>(null)
  const [activeCase, setActiveCase] = useState<FaultCase | null>(null)
  const [logs, setLogs] = useState<FaultActionLog[]>([])
  const [taskModalOpen, setTaskModalOpen] = useState(false)
  const [reviewModalOpen, setReviewModalOpen] = useState(false)
  const [remark, setRemark] = useState('')
  const [workflowDrawerOpen, setWorkflowDrawerOpen] = useState(false)
  const [selectedCaseIdForWorkflow, setSelectedCaseIdForWorkflow] = useState<string | null>(null)
  const [diagnosisDrawerOpen, setDiagnosisDrawerOpen] = useState(false)
  const [selectedCaseForDiagnosis, setSelectedCaseForDiagnosis] = useState<FaultCase | null>(null)

  const [filterStatus, setFilterStatus] = useState<string | undefined>()
  const [filterEquipmentId, setFilterEquipmentId] = useState('')
  const [filterEquipmentName, setFilterEquipmentName] = useState('')
  const [filterEquipmentCode, setFilterEquipmentCode] = useState('')

  // F4-1: 聚合视图开关
  const [groupView, setGroupView] = useState(false)

  const [taskForm] = Form.useForm()

  const currentTransitions = useMemo(() => {
    if (!activeCase?.status) return []
    return nextTransitions[activeCase.status] || []
  }, [activeCase?.status])

  // F4-1: 智能排序后的列表
  const sortedList = useMemo(() => smartSort(list), [list])

  // F4-1: 聚合视图分组数据
  const groupedCases = useMemo(() => groupCases(sortedList), [sortedList])

  const loadList = async (preferredCaseId?: string | null) => {
    setLoading(true)
    try {
      const res = await faultCaseApi.list({
        status: filterStatus,
        equipmentId: filterEquipmentId || undefined,
        equipmentName: filterEquipmentName || undefined,
        equipmentCode: filterEquipmentCode || undefined
      })
      const cases = Array.isArray(res) ? res : []
      setList(cases)

      if (preferredCaseId) {
        const hit = cases.find(item => item.id === preferredCaseId)
        if (hit) {
          setActiveId(preferredCaseId)
          return
        }
      }

      if (cases.length > 0 && (!activeId || !cases.some(item => item.id === activeId))) {
        setActiveId(cases[0].id)
      }
    } catch (e: any) {
      message.error(e?.message || '加载故障案例失败')
    } finally {
      setLoading(false)
    }
  }

  const loadDetail = async (id: string) => {
    try {
      const [detail, actionLogs] = await Promise.all([
        faultCaseApi.getById(id),
        faultCaseApi.getActionLogs(id)
      ])
      setActiveCase(detail)
      setLogs(Array.isArray(actionLogs) ? actionLogs : [])
    } catch (e: any) {
      message.error(e?.message || '加载案例详情失败')
    }
  }

  const triggerLoadList = () => {
    loadList(searchParams.get('caseId'))
  }

  useEffect(() => {
    triggerLoadList()
  }, [filterStatus, filterEquipmentId, filterEquipmentName, filterEquipmentCode, searchParams])

  useEffect(() => {
    if (activeId) {
      loadDetail(activeId)
    } else {
      setActiveCase(null)
      setLogs([])
    }
  }, [activeId])

  const onTransition = async (toStatus: 'IN_PROGRESS' | 'TO_VERIFY' | 'CLOSED') => {
    if (!activeCase) return
    try {
      const updated = await faultCaseApi.transition(activeCase.id, { toStatus, remark: remark || undefined })
      setActiveCase(updated)
      setRemark('')
      await Promise.all([triggerLoadList(), loadDetail(activeCase.id)])
      message.success('状态流转成功')
    } catch (e: any) {
      message.error(e?.message || '状态流转失败')
    }
  }

  const onToggleStep = async (index: number, checked: boolean) => {
    if (!activeCase) return
    const sourceSteps = activeCase.sopSteps || []
    const nextSteps = sourceSteps.map((step, i) => (i === index ? { ...step, done: checked } : step))

    try {
      const updated = await faultCaseApi.updateSopProgress(activeCase.id, {
        sopSteps: nextSteps,
        remark: 'update sop step'
      })
      setActiveCase(updated)
      await loadDetail(activeCase.id)
    } catch (e: any) {
      message.error(e?.message || 'SOP 更新失败')
    }
  }

  const onCreateTask = async () => {
    if (!activeCase) return
    try {
      const values = await taskForm.validateFields()
      const payload = {
        ...values,
        dueAt: values?.dueAt ? dayjs(values.dueAt).toISOString() : undefined
      }
      await faultCaseApi.createTask(activeCase.id, payload)
      setTaskModalOpen(false)
      taskForm.resetFields()
      await loadDetail(activeCase.id)
      message.success('任务创建成功')
    } catch (e: any) {
      if (e?.errorFields) return
      message.error(e?.message || '任务创建失败')
    }
  }

  const onSubmitReview = async (values: any) => {
    if (!activeCase) return
    await faultCaseApi.submitReview(activeCase.id, values)
    message.success('复盘提交成功')
    await loadDetail(activeCase.id)
  }

  const handleRediagnose = async () => {
    if (!selectedCaseForDiagnosis) return
    try {
      // 传递完整的故障案例信息
      await multiAgentApi.diagnoseFault({
        faultCaseId: selectedCaseForDiagnosis.id,
        workspaceId: selectedCaseForDiagnosis.workspaceId,
        equipmentId: selectedCaseForDiagnosis.equipmentId,
        faultTitle: selectedCaseForDiagnosis.title,
        faultDescription: selectedCaseForDiagnosis.description,
        mode: 'multi-expert'
      } as any)
      message.success('重新诊断已触发')
      await loadList(activeId)
      if (selectedCaseForDiagnosis.id) {
        const updated = await faultCaseApi.getById(selectedCaseForDiagnosis.id)
        if (typeof updated.agentCallChain === 'string') {
          try { (updated as any).agentCallChain = JSON.parse(updated.agentCallChain as any) } catch { (updated as any).agentCallChain = [] }
        }
        setSelectedCaseForDiagnosis(updated)
      }
    } catch (e: any) {
      message.error(e?.message || '重新诊断失败')
    }
  }

  const goToSource = (item: any) => {
    if (item.sourceType === 'diagnosis' && item.sourceId) {
      navigate(`/diagnosis/${item.sourceId}`)
      return
    }
    if ((item.sourceType === 'fault' || item.sourceType === 'maintenance' || item.sourceType === 'spare') && item.equipmentId) {
      const tab = item.sourceType === 'fault' ? 'faults' : item.sourceType === 'maintenance' ? 'maintenance' : 'parts'
      navigate(`/equipment/${item.equipmentId}?tab=${tab}&sourceType=${item.sourceType}&sourceId=${item.sourceId}`)
      return
    }
    message.info('该引用暂不支持跳转')
  }

  // ── 案例列表项（复用）────────────────────────────────────────
  const renderCaseItem = (item: FaultCase) => (
    <List.Item
      key={item.id}
      className={item.id === activeId ? styles.activeItem : ''}
      onClick={() => setActiveId(item.id)}
      style={{ cursor: 'pointer' }}
    >
      <List.Item.Meta
        title={<span>{item.title}</span>}
        description={<span>{item.description || '无描述'}</span>}
      />
      <Space direction="vertical" align="end" size={2}>
        <Tag>{item.status}</Tag>
        {item.workflowExecutionId && (() => {
          const wfStatus = item.workflowExecutionStatus as WorkflowExecutionStatus | undefined
          if ((wfStatus as any) === 'RUNNING') return <Tag color="processing">工作流进行中</Tag>
          if ((wfStatus as any) === 'COMPLETED') return <Tag color="success">已完成</Tag>
          if ((wfStatus as any) === 'FAILED') return <Tag color="error">工作流失败</Tag>
          return null
        })()}
        {item.diagnosisConfidence !== undefined && (
          <ConfidenceMeter size="small" confidence={item.diagnosisConfidence} />
        )}
        <Button
          type="link"
          size="small"
          onClick={(e) => {
            e.stopPropagation()
            // agentCallChain 后端返回 JSON 字符串，需要 parse 成数组
            const parsed = { ...item }
            if (typeof parsed.agentCallChain === 'string') {
              try { (parsed as any).agentCallChain = JSON.parse(parsed.agentCallChain as any) } catch { (parsed as any).agentCallChain = [] }
            }
            setSelectedCaseForDiagnosis(parsed)
            setDiagnosisDrawerOpen(true)
          }}
        >
          查看诊断
        </Button>
        {item.workflowExecutionId && (
          <Button
            type="link"
            size="small"
            onClick={(e) => { e.stopPropagation(); setSelectedCaseIdForWorkflow(item.id); setWorkflowDrawerOpen(true) }}
          >
            查看工作流
          </Button>
        )}
      </Space>
    </List.Item>
  )

  // ── 聚合视图 Collapse items ───────────────────────────────────
  const collapseItems = useMemo(() => {
    return Object.entries(groupedCases).map(([groupKey, cases]) => ({
      key: groupKey,
      label: (
        <Space>
          <Typography.Text strong>{groupKey}</Typography.Text>
          <Tag>{cases.length} 条</Tag>
          <Space size={4}>
            {cases.map((c) => (
              <span
                key={c.id}
                title={`置信度: ${c.diagnosisConfidence !== undefined ? (c.diagnosisConfidence * 100).toFixed(0) + '%' : '未知'}`}
                style={{
                  display: 'inline-block',
                  width: 8,
                  height: 8,
                  borderRadius: '50%',
                  backgroundColor: confidenceDot(c.diagnosisConfidence),
                }}
              />
            ))}
          </Space>
        </Space>
      ),
      children: (
        <List
          dataSource={cases}
          rowKey="id"
          locale={{ emptyText: '暂无案例' }}
          renderItem={renderCaseItem}
        />
      ),
    }))
  }, [groupedCases, activeId])

  return (
    <>
      <div className={styles.container}>
        <div className={styles.toolbar}>
          <Space wrap>
            <Select
              allowClear
              placeholder="状态过滤"
              style={{ width: 160 }}
              options={statusOptions}
              value={filterStatus}
              onChange={(v) => setFilterStatus(v)}
            />
            <Input
              placeholder="设备ID过滤"
              value={filterEquipmentId}
              onChange={(e) => setFilterEquipmentId(e.target.value)}
              style={{ width: 220 }}
              onPressEnter={triggerLoadList}
            />
            <Input
              placeholder="设备名称过滤"
              value={filterEquipmentName}
              onChange={(e) => setFilterEquipmentName(e.target.value)}
              style={{ width: 220 }}
              onPressEnter={triggerLoadList}
            />
            <Input
              placeholder="设备编号过滤"
              value={filterEquipmentCode}
              onChange={(e) => setFilterEquipmentCode(e.target.value)}
              style={{ width: 220 }}
              onPressEnter={triggerLoadList}
            />
            <Button onClick={triggerLoadList}>查询</Button>
            {/* F4-1: 聚合视图开关 */}
            <Space size={6}>
              <Switch
                checked={groupView}
                onChange={(v) => setGroupView(v)}
                size="small"
              />
              <Typography.Text>聚合视图</Typography.Text>
            </Space>
          </Space>
        </div>

        <Row gutter={16}>
          <Col span={7}>
            <Card title="故障案例池" loading={loading} className={styles.panel}>
              {/* F4-1: 列表视图 vs 聚合视图 */}
              {groupView ? (
                <Collapse
                  size="small"
                  items={collapseItems}
                  defaultActiveKey={Object.keys(groupedCases).slice(0, 1)}
                />
              ) : (
                <List
                  dataSource={sortedList}
                  rowKey="id"
                  locale={{ emptyText: '暂无案例' }}
                  renderItem={renderCaseItem}
                />
              )}
            </Card>
          </Col>

          <Col span={10}>
            <Card title="案例详情与SOP" className={styles.panel}>
              {!activeCase ? (
                <Typography.Text type="secondary">请选择左侧案例</Typography.Text>
              ) : (
                <>
                  <Space direction="vertical" style={{ width: '100%' }}>
                    <Typography.Title level={5} style={{ marginBottom: 0 }}>{activeCase.title}</Typography.Title>
                    <Typography.Paragraph type="secondary" style={{ marginBottom: 8 }}>
                      {activeCase.description || '无描述'}
                    </Typography.Paragraph>
                    <Space>
                      <Tag color="processing">状态：{activeCase.status}</Tag>
                      <Tag color="warning">风险：{activeCase.riskLevel || 'MEDIUM'}</Tag>
                    </Space>

                    <SopExecutionTracker
                      steps={activeCase.sopSteps || []}
                      progress={activeCase.sopProgress || 0}
                      onToggleStep={onToggleStep}
                    />

                    <Typography.Text strong>建议备件</Typography.Text>
                    <Space wrap>
                      {(activeCase.recommendedParts || []).map((part, idx) => (
                        <Tag key={`${part}-${idx}`}>{part}</Tag>
                      ))}
                    </Space>

                    <Typography.Text strong>相似案例引用</Typography.Text>
                    <List
                      size="small"
                      dataSource={activeCase.citations || []}
                      locale={{ emptyText: '暂无引用' }}
                      renderItem={(item: any) => (
                        <List.Item actions={[<Button type="link" onClick={() => goToSource(item)}>查看来源</Button>]}>
                          <List.Item.Meta
                            title={<Space><span>{item.title || '未命名引用'}</span><Tag>{item.sourceType}</Tag></Space>}
                            description={<Typography.Paragraph ellipsis={{ rows: 2 }} style={{ marginBottom: 0 }}>{item.content}</Typography.Paragraph>}
                          />
                        </List.Item>
                      )}
                    />
                  </Space>
                </>
              )}
            </Card>
          </Col>

          <Col span={7}>
            <Card title="处置动作与审计" className={styles.panel}>
              {!activeCase ? (
                <Typography.Text type="secondary">请选择左侧案例</Typography.Text>
              ) : (
                <Space direction="vertical" style={{ width: '100%' }}>
                  <Typography.Text>状态流转</Typography.Text>
                  <Space wrap>
                    {currentTransitions.map((item) => (
                      <Button key={item.value} type="primary" onClick={() => onTransition(item.value)}>
                        {item.label}
                      </Button>
                    ))}
                    {activeCase.status === 'CLOSED' && (
                      <Button onClick={() => setReviewModalOpen(true)}>案例复盘</Button>
                    )}
                    {currentTransitions.length === 0 && <Typography.Text type="secondary">当前无可执行流转</Typography.Text>}
                  </Space>
                  <Input.TextArea
                    value={remark}
                    onChange={(e) => setRemark(e.target.value)}
                    placeholder="流转备注（可选）"
                    rows={3}
                  />

                  <Button onClick={() => setTaskModalOpen(true)}>创建处置任务</Button>

                  {/* 一键派工：从故障案例创建工单并分派 */}
                  <Button 
                    type="primary" 
                    icon={<ScheduleOutlined />} 
                    disabled={activeCase.status !== 'PENDING_DIAGNOSIS' || !!activeCase.workOrderId}
                    onClick={async () => {
                      if (!activeCase) return
                      try {
                        // 调用一键派工 API
                        const workOrder = await schedulingApi.dispatchFromFaultCase({
                          faultCaseId: activeCase.id,
                        })
                        message.success(`工单 ${workOrder.orderNumber} 已创建并分派给 ${workOrder.assignedTechnicianName || '技术人员'}`)
                        // 刷新详情和列表
                        await Promise.all([loadDetail(activeCase.id), triggerLoadList()])
                      } catch (e: any) {
                        message.error(e?.message || '派工失败')
                      }
                    }}
                  >
                    一键派工
                  </Button>
                  {activeCase.workOrderId && (
                    <Tag color="success">已派工: {activeCase.workOrderId}</Tag>
                  )}
                  <Button icon={<FileTextOutlined />} onClick={() => navigate('/maintenance-schedule')}>
                    查看排程中心
                  </Button>

                  {/* 根因分析(RCA)面板 */}
                  <RcaAnalysisPanel
                    faultCaseId={activeCase.id}
                    equipmentId={activeCase.equipmentId}
                  />

                  <Typography.Text strong>审计日志</Typography.Text>
                  {/* F4-2: 语义化日志展示 */}
                  <List
                    size="small"
                    dataSource={logs}
                    locale={{ emptyText: '暂无日志' }}
                    renderItem={(log) => (
                      <List.Item>
                        <div>
                          <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                            {log.icon && ICON_MAP[log.icon] && (
                              <span style={{ color: '#1677ff', fontSize: 14 }}>{ICON_MAP[log.icon]}</span>
                            )}
                            <Tag>{log.displayText || log.action}</Tag>
                            <span style={{ fontSize: 12, color: '#666' }}>
                              {log.fromStatus || '-'} → {log.toStatus || '-'}
                            </span>
                          </div>
                          <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                            {log.operatorId || 'unknown'} · {log.occurredAt || ''}
                          </Typography.Text>
                        </div>
                      </List.Item>
                    )}
                  />
                </Space>
              )}
            </Card>
          </Col>
        </Row>

        <Modal
          title="创建处置任务"
          open={taskModalOpen}
          onCancel={() => setTaskModalOpen(false)}
          onOk={onCreateTask}
        >
          <Form form={taskForm} layout="vertical">
            <Form.Item name="title" label="任务标题" rules={[{ required: true, message: '请输入任务标题' }]}>
              <Input />
            </Form.Item>
            <Form.Item name="assignee" label="负责人">
              <Input />
            </Form.Item>
            <Form.Item name="dueAt" label="截止时间">
              <DatePicker showTime style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="priority" label="优先级" initialValue="MEDIUM">
              <Select
                options={[
                  { label: '低', value: 'LOW' },
                  { label: '中', value: 'MEDIUM' },
                  { label: '高', value: 'HIGH' }
                ]}
              />
            </Form.Item>
          </Form>
        </Modal>
      </div>

      <ReviewForm
        visible={reviewModalOpen}
        caseId={activeCase?.id || ''}
        onClose={() => setReviewModalOpen(false)}
        onSubmit={onSubmitReview}
      />
      <WorkflowStatusDrawer
        open={workflowDrawerOpen}
        faultCaseId={selectedCaseIdForWorkflow}
        onClose={() => { setWorkflowDrawerOpen(false); setSelectedCaseIdForWorkflow(null) }}
      />
      {/* F4-3: 诊断详情 Drawer，底部集成 DiagnosisRating */}
      <Drawer
        title="诊断详情"
        open={diagnosisDrawerOpen}
        onClose={() => { setDiagnosisDrawerOpen(false); setSelectedCaseForDiagnosis(null) }}
        width={600}
      >
        {selectedCaseForDiagnosis && (
          <Space direction="vertical" style={{ width: '100%' }} size={24}>
            <div style={{ display: 'flex', justifyContent: 'center' }}>
              <ConfidenceMeter
                confidence={selectedCaseForDiagnosis.diagnosisConfidence ?? 0}
                recommendedPath={(selectedCaseForDiagnosis as any).recommendedPath}
                explanation={selectedCaseForDiagnosis.diagnosisExplanation}
                onRediagnose={handleRediagnose}
              />
            </div>
            <AgentCallChainViewer
              callChain={selectedCaseForDiagnosis.agentCallChain ?? []}
              debateRounds={(selectedCaseForDiagnosis as any).debateRounds}
              confidence={selectedCaseForDiagnosis.diagnosisConfidence}
              explanation={selectedCaseForDiagnosis.diagnosisExplanation}
            />
            {/* F4-3: 评分组件 */}
            <DiagnosisRating
              caseId={selectedCaseForDiagnosis.id}
              currentRating={selectedCaseForDiagnosis.diagnosisRating}
              onRated={async () => {
                const updated = await faultCaseApi.getById(selectedCaseForDiagnosis.id)
                setSelectedCaseForDiagnosis(updated)
              }}
            />
          </Space>
        )}
      </Drawer>
    </>
  )
}

export default FaultCommandCenter
