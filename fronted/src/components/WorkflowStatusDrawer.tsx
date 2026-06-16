import React, { useEffect, useState } from 'react'
import {
  Drawer, Timeline, Tag, Button, Spin, Empty, Popconfirm, Typography, Space,
  Progress, Tooltip, Collapse, Descriptions,
} from 'antd'
import {
  CheckCircleOutlined, LoadingOutlined, ClockCircleOutlined,
  RollbackOutlined, ReloadOutlined, ExclamationCircleOutlined,
} from '@ant-design/icons'
import { faultCaseApi, WorkflowExecutionStatus, WorkflowCheckpoint } from '@/services/faultCaseApi'
import { workflowApi } from '@/services/workflowApi'

const { Text } = Typography

interface Props {
  open: boolean
  faultCaseId: string | null
  onClose: () => void
}

/** 节点名称语义化映射 */
const NODE_LABELS: Record<string, string> = {
  'start':               '开始',
  'fault_diagnosis':     '多智能体诊断',
  'confidence_decision': '置信度决策',
  'human_approval':      '人工审批',
  'auto_sop':            '自动生成SOP',
  're_diagnosis_prompt': '补充信息请求',
  'inspection_guide':    '引导现场检查',
  'safety_check':        '安全隔离确认',
  'end':                 '完成',
  'end_auto':            '完成（自动）',
  'end_manual':          '完成（人工）',
  'end_rediag':          '完成（复诊）',
  'end_expert':          '完成（专家）',
  'end_approve':         '完成（审批）',
  'end_inspect':         '完成（检查）',
  'end_check':           '完成（待检）',
}

function nodeLabel(node: string) {
  return NODE_LABELS[node] ?? node
}

function checkpointIcon(status: string) {
  if (status === 'completed') return <CheckCircleOutlined style={{ color: '#52c41a' }} />
  if (status === 'running')   return <LoadingOutlined    style={{ color: '#1677ff' }} />
  if (status === 'failed')    return <ExclamationCircleOutlined style={{ color: '#ff4d4f' }} />
  return <ClockCircleOutlined style={{ color: '#d9d9d9' }} />
}

function checkpointColor(status: string) {
  if (status === 'completed') return 'green'
  if (status === 'running')   return 'blue'
  if (status === 'failed')    return 'red'
  return 'default'
}

/** 把节点输出渲染为可读的 Descriptions */
function renderOutputs(outputs: Record<string, any>) {
  // 过滤掉内容过长的 callChain 等字段，单独处理
  const SKIP_KEYS = new Set(['diagnosisCallChain', 'agentCallChain'])
  const entries = Object.entries(outputs).filter(([k]) => !SKIP_KEYS.has(k))
  if (entries.length === 0) return null
  return (
    <Descriptions size="small" column={1} bordered style={{ marginTop: 6, fontSize: 12 }}>
      {entries.map(([k, v]) => (
        <Descriptions.Item key={k} label={<Text type="secondary" style={{ fontSize: 11 }}>{k}</Text>}>
          <Text style={{ fontSize: 12, wordBreak: 'break-all' }}>
            {typeof v === 'object' ? JSON.stringify(v, null, 2) : String(v ?? '')}
          </Text>
        </Descriptions.Item>
      ))}
    </Descriptions>
  )
}

const WorkflowStatusDrawer: React.FC<Props> = ({ open, faultCaseId, onClose }) => {
  const [loading, setLoading] = useState(false)
  const [rolling, setRolling] = useState(false)
  const [status, setStatus] = useState<WorkflowExecutionStatus | null>(null)

  const load = async () => {
    if (!faultCaseId) return
    setLoading(true)
    try {
      const res = await faultCaseApi.getWorkflowStatus(faultCaseId)
      console.log('[WorkflowStatusDrawer] 工作流状态数据:', res)
      console.log('[WorkflowStatusDrawer] checkpoints:', res.checkpoints)
      if (res.checkpoints && res.checkpoints.length > 0) {
        res.checkpoints.forEach((cp, idx) => {
          console.log(`[WorkflowStatusDrawer] checkpoint[${idx}]:`, {
            nodeId: cp.nodeId,
            nodeName: cp.nodeName,
            status: cp.status,
            hasOutputs: !!cp.outputs,
            outputs: cp.outputs
          })
        })
      }
      setStatus(res)
    } catch (e) {
      console.error('Failed to load workflow status', e)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (open && faultCaseId) load()
  }, [open, faultCaseId])

  const handleRollback = async () => {
    if (!faultCaseId || !status) return
    setRolling(true)
    try {
      const executionId = status.workflowExecutionId
      const rollbackToNode = status.rollbackToNode ?? 'fault_diagnosis'
      if (executionId) {
        await workflowApi.rollbackExecution(executionId, rollbackToNode)
      } else {
        await faultCaseApi.rollbackWorkflow(faultCaseId)
      }
      await load()
    } finally {
      setRolling(false)
    }
  }

  const overallStatus = () => {
    if (!status || status.status === 'NOT_TRIGGERED') return { color: 'default',    text: '未触发' }
    if (status.status === 'running'  || status.status === 'RUNNING')   return { color: 'processing', text: '进行中' }
    if (status.status === 'completed'|| status.status === 'COMPLETED') return { color: 'success',    text: '已完成' }
    if (status.status === 'failed'   || status.status === 'FAILED')    return { color: 'error',      text: '失败' }
    if (status.status === 'waiting_approval') return { color: 'warning', text: '等待审批' }
    return { color: 'default', text: status.status }
  }

  const renderContent = () => {
    if (loading) return <div style={{ textAlign: 'center', padding: 40 }}><Spin /></div>
    if (!status || status.status === 'NOT_TRIGGERED') {
      return <Empty description="该案例尚未触发工作流" />
    }

    const { color, text } = overallStatus()

    return (
      <Space direction="vertical" style={{ width: '100%' }} size={16}>
        {/* 总体状态 + 进度 */}
        <div>
          <Space style={{ marginBottom: 8 }}>
            <Tag color={color}>{text}</Tag>
            {status.currentNode && (
              <Text type="secondary">当前节点：{nodeLabel(status.currentNode)}</Text>
            )}
          </Space>
          {status.progress !== undefined && (
            <Progress
              percent={status.progress}
              strokeColor={status.status === 'FAILED' || status.status === 'failed' ? '#ff4d4f' : undefined}
              size="small"
            />
          )}
        </div>

        {/* 节点时间线 */}
        {status.checkpoints && status.checkpoints.length > 0 && (
          <Timeline
            items={status.checkpoints.map((cp: WorkflowCheckpoint) => {
              const label = cp.nodeName ? cp.nodeName : nodeLabel(cp.nodeId ?? cp.node ?? '')
              const hasOutputs = cp.outputs && Object.keys(cp.outputs).length > 0
              const hasError = cp.errorInfo && Object.keys(cp.errorInfo).length > 0

              return {
                dot: checkpointIcon(cp.status),
                color: checkpointColor(cp.status),
                children: (
                  <div>
                    <Space wrap>
                      <Text strong={cp.status === 'running'}>{label}</Text>
                      {cp.durationMs != null && (
                        <Text type="secondary" style={{ fontSize: 11 }}>
                          {(cp.durationMs / 1000).toFixed(1)}s
                        </Text>
                      )}
                      {cp.path && <Tag style={{ fontSize: 11 }}>{cp.path}</Tag>}
                      <Tag
                        color={checkpointColor(cp.status)}
                        style={{ fontSize: 10 }}
                      >
                        {cp.status}
                      </Tag>
                    </Space>

                    {/* 节点输出折叠面板 */}
                    {(hasOutputs || hasError) && (
                      <Collapse
                        ghost
                        size="small"
                        style={{ marginTop: 4 }}
                        items={[{
                          key: '1',
                          label: <Text type="secondary" style={{ fontSize: 11 }}>查看输出</Text>,
                          children: (
                            <div>
                              {hasOutputs && renderOutputs(cp.outputs!)}
                              {hasError && (
                                <Descriptions size="small" column={1} bordered style={{ marginTop: 4 }}>
                                  {Object.entries(cp.errorInfo!).map(([k, v]) => (
                                    <Descriptions.Item
                                      key={k}
                                      label={<Text type="danger" style={{ fontSize: 11 }}>{k}</Text>}
                                    >
                                      <Text type="danger" style={{ fontSize: 12 }}>{String(v)}</Text>
                                    </Descriptions.Item>
                                  ))}
                                </Descriptions>
                              )}
                            </div>
                          ),
                        }]}
                      />
                    )}
                  </div>
                ),
              }
            })}
          />
        )}

        {/* 回滚按钮 */}
        {status.canRollback && (
          <Popconfirm
            title="确认软回滚？"
            description={`将回滚到「${nodeLabel(status.rollbackToNode ?? 'fault_diagnosis')}」节点，已执行步骤记录保留但标记为作废。`}
            onConfirm={handleRollback}
            okText="确认回滚"
            cancelText="取消"
          >
            <Button danger icon={<RollbackOutlined />} loading={rolling} style={{ marginTop: 8 }}>
              回滚到诊断节点
            </Button>
          </Popconfirm>
        )}
      </Space>
    )
  }

  return (
    <Drawer
      title="工作流执行状态"
      open={open}
      onClose={onClose}
      width={520}
      extra={
        <Tooltip title="刷新">
          <Button type="text" icon={<ReloadOutlined />} onClick={load} loading={loading} />
        </Tooltip>
      }
    >
      {renderContent()}
    </Drawer>
  )
}

export default WorkflowStatusDrawer
