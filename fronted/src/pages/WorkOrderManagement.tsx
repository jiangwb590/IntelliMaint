import React, { useState, useEffect } from 'react'
import { Card, Tag, Button, Input, Select, Modal, Form, Progress, Spin, Table, Tooltip, Avatar, Empty, message } from 'antd'
import {
  SearchOutlined,
  AppstoreOutlined,
  UnorderedListOutlined,
  PlusOutlined,
  RobotOutlined,
  InboxOutlined,
  LoadingOutlined,
  CheckCircleOutlined,
  ThunderboltOutlined,
  ToolOutlined,
  BarChartOutlined,
  UserOutlined,
  ExclamationCircleOutlined,
  CheckOutlined,
} from '@ant-design/icons'
import { Bar, Pie } from '@ant-design/charts'
import { useNavigate } from 'react-router-dom'
import styles from './WorkOrderManagement.module.css'
import { faultCaseApi } from '@/services/faultCaseApi'
import type { FaultCase } from '@/services/faultCaseApi'
import { getTechnicians, dispatchFromFaultCase } from '@/services/schedulingApi'
import { equipmentApi } from '@/services/equipmentApi'

/* ────────── 类型 ────────── */

interface KanbanCard {
  id: string
  code: string
  title: string
  device: string
  deviceIcon: string
  zone: string
  priority: 'urgent' | 'high' | 'normal' | 'low'
  priorityText: string
  type: string
  typeTag: string
  progress?: number
  assignee?: string
  assigneeAvatar?: string
  assigneeColor?: string
  timeAgo: string
  aiSuggestion?: string
  statusText?: string
}

type ViewMode = 'kanban' | 'list'

/* ────────── 辅助：FaultCase → KanbanCard ────────── */

const mapFaultCaseToKanbanCard = (fc: any): KanbanCard => {
  const priorityMapping: Record<string, { priority: KanbanCard['priority']; priorityText: string }> = {
    'HIGH': { priority: 'urgent', priorityText: '紧急' },
    'MEDIUM': { priority: 'high', priorityText: '高优先' },
    'LOW': { priority: 'normal', priorityText: '普通' },
  }
  const p = priorityMapping[fc.riskLevel] ?? { priority: 'normal' as const, priorityText: '普通' }
  const typeTag = fc.type === 'PREVENTIVE' ? '维保' : fc.type === 'INSPECTION' ? '巡检' : '故障'
  return {
    id: fc.id ?? '',
    code: `WO-${(fc.id ?? '').slice(0, 4) || '0000'}`,
    title: fc.title ?? '未知故障',
    device: fc.equipmentName ?? '-',
    deviceIcon: '⚙️',
    zone: fc.zone ?? '-',
    priority: p.priority,
    priorityText: p.priorityText,
    type: fc.type ?? 'FAULT',
    typeTag,
    timeAgo: fc.createdAt ? new Date(fc.createdAt).toLocaleString('zh-CN') : '-',
    assignee: fc.assignee,
    assigneeAvatar: fc.assignee?.[0],
    statusText: fc.status,
  }
}

/* ────────── 组件 ────────── */

const WorkOrderManagement: React.FC = () => {
  const navigate = useNavigate()
  const [viewMode, setViewMode] = useState<ViewMode>('kanban')
  const [searchText, setSearchText] = useState('')
  const [priorityFilter, setPriorityFilter] = useState<string | undefined>(undefined)
  const [typeFilter, setTypeFilter] = useState<string | undefined>(undefined)
  const [createModalOpen, setCreateModalOpen] = useState(false)
  const [dispatchModalOpen, setDispatchModalOpen] = useState(false)
  const [selectedCard, setSelectedCard] = useState<KanbanCard | null>(null)
  const [detailModalOpen, setDetailModalOpen] = useState(false)
  const [form] = Form.useForm()
  const [loading, setLoading] = useState(false)
  const [cases, setCases] = useState<FaultCase[]>([])
  const [technicianList, setTechnicianList] = useState<any[]>([])
  const [equipmentList, setEquipmentList] = useState<any[]>([])
  const [selectedTechnicianId, setSelectedTechnicianId] = useState<string | undefined>(undefined)
  const [dispatchLoading, setDispatchLoading] = useState(false)

  useEffect(() => {
    const fetchCases = async () => {
      try {
        const res = await faultCaseApi.list({})
        if (Array.isArray(res)) setCases(res)
      } catch { /* API request failed */ }
    }
    const fetchTechnicians = async () => {
      try {
        const res = await getTechnicians()
        if (Array.isArray(res)) setTechnicianList(res)
      } catch { /* API request failed */ }
    }
    const fetchEquipments = async () => {
      try {
        const res = await equipmentApi.list()
        if (Array.isArray(res)) setEquipmentList(res)
      } catch { /* API request failed */ }
    }
    fetchCases()
    fetchTechnicians()
    fetchEquipments()
  }, [])

  /* ── 从 API 数据映射 ── */
  const mappedCards = cases.map(mapFaultCaseToKanbanCard)
  const pendingCards = mappedCards.filter((_, i) => cases[i]?.status === 'PENDING_DIAGNOSIS')
  const processingCards = mappedCards.filter((_, i) => cases[i]?.status === 'IN_PROGRESS')
  const reviewCards = mappedCards.filter((_, i) => cases[i]?.status === 'TO_VERIFY')
  const doneCards = mappedCards.filter((_, i) => cases[i]?.status === 'CLOSED')

  /* ── KPI ── */
  const kpis = [
    { label: '待派单', value: pendingCards.length, color: '#ff4d4f', bg: '#fff2f0', hint: `含${pendingCards.filter(c => c.priority === 'urgent').length}个紧急工单`, icon: <ExclamationCircleOutlined /> },
    { label: '处理中', value: processingCards.length, color: '#faad14', bg: '#fffbe6', hint: processingCards.length > 0 ? `${processingCards.length}个工单处理中` : '暂无处理中工单', icon: <LoadingOutlined /> },
    { label: '待验收', value: reviewCards.length, color: '#1677ff', bg: '#e6f4ff', hint: reviewCards.length > 0 ? '等待工程师验收' : '暂无待验收工单', icon: <CheckCircleOutlined /> },
    { label: '今日已完成', value: doneCards.length, color: '#52c41a', bg: '#f6ffed', hint: doneCards.length > 0 ? `已完成${doneCards.length}个工单` : '暂无已完成工单', icon: <CheckOutlined /> },
  ]

  /* ── 看板列 ── */
  const kanbanColumns = [
    { key: 'pending', title: '待派单', icon: <InboxOutlined />, color: '#ff4d4f', borderColor: '#ff4d4f', count: pendingCards.length, cards: pendingCards },
    { key: 'processing', title: '处理中', icon: <LoadingOutlined />, color: '#faad14', borderColor: '#faad14', count: processingCards.length, cards: processingCards },
    { key: 'review', title: '待验收', icon: <CheckCircleOutlined />, color: '#1677ff', borderColor: '#1677ff', count: reviewCards.length, cards: reviewCards },
    { key: 'done', title: '今日已完成', icon: <CheckCircleOutlined />, color: '#52c41a', borderColor: '#52c41a', count: doneCards.length, cards: doneCards },
  ]

  /* ── 优先级颜色 ── */
  const priorityColorMap: Record<string, string> = { urgent: '#ff4d4f', high: '#fa8c16', normal: '#1677ff', low: '#d9d9d9' }
  const priorityTagColorMap: Record<string, string> = { urgent: 'red', high: 'orange', normal: 'blue', low: 'default' }
  const typeTagColorMap: Record<string, string> = { 故障: 'orange', 维保: 'blue', 巡检: 'cyan', 技改: 'purple' }

  /* ── 工单详情弹窗 ── */
  const openDetail = (card: KanbanCard) => {
    setSelectedCard(card)
    setDetailModalOpen(true)
  }

  /* ── AI智能派单弹窗 ── */
  const openDispatch = (card: KanbanCard) => {
    setSelectedCard(card)
    setDispatchModalOpen(true)
  }

  /* ── 创建工单 ── */
  const handleCreate = async () => {
    try { await form.validateFields() } catch { return }
    setLoading(true)
    setTimeout(() => {
      setLoading(false)
      setCreateModalOpen(false)
      form.resetFields()
      Modal.success({ title: '工单创建成功', content: '工单 WO-2604-0090 已创建，正在派单...' })
    }, 1000)
  }

  /* ── 图表配置 ── */
  const trendData: { date: string; value: number; type: string }[] = []

  const barConfig = {
    data: trendData,
    xField: 'date',
    yField: 'value',
    colorField: 'type',
    group: true,
    height: 200,
    color: ['#ff7875', '#4096ff'],
    style: { radiusTopLeft: 3, radiusTopRight: 3 },
    interaction: { tooltip: { marker: false } },
  }

  const pieData: { type: string; value: number }[] = []

  const pieConfig = {
    data: pieData,
    angleField: 'value',
    colorField: 'type',
    height: 200,
    innerRadius: 0.55,
    color: ['#ff7875', '#4096ff', '#ffc53d', '#9254de', '#d9d9d9'],
    label: { text: (d: any) => `${d.type} ${d.value}%`, style: { fontSize: 11 } },
    interaction: { tooltip: { marker: false } },
  }

  /* ── 列表视图列 ── */
  const listColumns = [
    { title: '工单号', dataIndex: 'code', key: 'code', width: 140, render: (v: string) => <span style={{ fontFamily: 'monospace', fontSize: 12 }}>{v}</span> },
    { title: '标题', dataIndex: 'title', key: 'title', ellipsis: true },
    { title: '设备', dataIndex: 'device', key: 'device', width: 160 },
    { title: '优先级', dataIndex: 'priorityText', key: 'priority', width: 80, render: (v: string, r: KanbanCard) => <Tag color={priorityTagColorMap[r.priority]}>{v}</Tag> },
    { title: '类型', dataIndex: 'typeTag', key: 'type', width: 80, render: (v: string) => <Tag color={typeTagColorMap[v]}>{v}</Tag> },
    { title: '负责人', dataIndex: 'assignee', key: 'assignee', width: 100, render: (v: string) => v || '-' },
    { title: '时间', dataIndex: 'timeAgo', key: 'timeAgo', width: 120 },
    { title: '操作', key: 'action', width: 100, render: (_: any, r: KanbanCard) => <Button type="link" size="small" onClick={() => openDetail(r)}>详情</Button> },
  ]

  const allCards = [...pendingCards, ...processingCards, ...reviewCards, ...doneCards]

  return (
    <div className={styles.container}>
      {/* 页头 */}
      <div className={styles.pageHeader}>
        <div>
          <div className={styles.pageTitle}>工单管理</div>
          <div className={styles.pageSub}>全流程工单闭环：上报 → 派单 → 处置 → 验收 → 复盘</div>
        </div>
        <div className={styles.pageActions}>
          <Button icon={<BarChartOutlined />} onClick={() => navigate('/reports')}>统计分析</Button>
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateModalOpen(true)}>创建工单</Button>
        </div>
      </div>

      {/* KPI */}
      <div className={styles.kpiRow}>
        {kpis.map((k, i) => (
          <div key={i} className={styles.kpiCard} style={{ borderLeft: `3px solid ${k.color}` }}>
            <div className={styles.kpiLabel}>{k.icon} {k.label}</div>
            <div className={styles.kpiValue} style={{ color: k.color }}>{k.value}</div>
            <div className={styles.kpiHint}>{k.hint}</div>
          </div>
        ))}
      </div>

      {/* 工具栏 */}
      <div className={styles.toolbarCard}>
        <div className={styles.toolbar}>
          <div className={styles.toolbarLeft}>
            <div className={styles.viewTabs}>
              <div className={`${styles.viewTab} ${viewMode === 'kanban' ? styles.viewTabActive : ''}`} onClick={() => setViewMode('kanban')}>
                <AppstoreOutlined /> 看板视图
              </div>
              <div className={`${styles.viewTab} ${viewMode === 'list' ? styles.viewTabActive : ''}`} onClick={() => setViewMode('list')}>
                <UnorderedListOutlined /> 列表视图
              </div>
            </div>
            <div className={styles.divider} />
            <Input placeholder="搜索工单号/设备/描述..." prefix={<SearchOutlined />} allowClear style={{ width: 240 }} value={searchText} onChange={e => setSearchText(e.target.value)} />
            <Select placeholder="全部优先级" allowClear style={{ width: 120 }} value={priorityFilter} onChange={setPriorityFilter} options={[
              { value: 'urgent', label: '紧急' }, { value: 'high', label: '高' }, { value: 'normal', label: '普通' }, { value: 'low', label: '低' },
            ]} />
            <Select placeholder="全部类型" allowClear style={{ width: 140 }} value={typeFilter} onChange={setTypeFilter} options={[
              { value: 'FAULT', label: '故障维修' }, { value: 'PREVENTIVE', label: '预防维保' }, { value: 'INSPECTION', label: '巡检异常' }, { value: 'TECHNICAL', label: '技改' },
            ]} />
          </div>
          <div className={styles.toolbarRight}>
            <span style={{ fontSize: 13, color: '#8c8c8c' }}>今日 {new Date().toLocaleDateString('zh-CN')}</span>
          </div>
        </div>
      </div>

      {/* 看板视图 */}
      {viewMode === 'kanban' && (
        <div className={styles.kanbanBoard}>
          {kanbanColumns.map(col => (
            <div key={col.key} className={styles.kanbanCol}>
              <div className={styles.kanbanColHeader} style={{ borderBottomColor: col.borderColor }}>
                <div className={styles.kanbanColTitle}>
                  {col.icon} {col.title}
                </div>
                <span className={styles.kanbanCount} style={{ background: col.color + '18', color: col.color }}>{col.count}</span>
              </div>
              {col.cards.map(card => (
                <div key={card.id} className={`${styles.kanbanCard} ${styles[`card_${card.priority}`]}`} onClick={() => openDetail(card)}>
                  <div className={styles.woId}>{card.code}</div>
                  <div className={styles.woTitle}>{card.title}</div>
                  <div className={styles.woDevice}>{card.deviceIcon} {card.device} · {card.zone}</div>

                  {/* AI诊断建议 */}
                  {card.aiSuggestion && (
                    <div className={styles.aiSuggestion}>
                      <ThunderboltOutlined /> AI诊断：{card.aiSuggestion}
                    </div>
                  )}

                  {/* 维修进度 */}
                  {card.progress != null && (
                    <div style={{ marginTop: 8 }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, color: '#8c8c8c', marginBottom: 4 }}>
                        <span>维修进度</span><span>{card.progress}%</span>
                      </div>
                      <Progress percent={card.progress} showInfo={false} strokeColor={card.progress >= 80 ? '#1677ff' : '#faad14'} size="small" />
                    </div>
                  )}

                  {/* 验收提示 */}
                  {card.statusText && (
                    <div className={styles.reviewHint}>
                      <CheckCircleOutlined /> {card.statusText}
                    </div>
                  )}

                  {/* 底部元信息 */}
                  <div className={styles.woMeta}>
                    <div style={{ display: 'flex', gap: 6 }}>
                      <Tag color={priorityTagColorMap[card.priority]} style={{ margin: 0, fontSize: 11 }}>{card.priorityText}</Tag>
                      <Tag color={typeTagColorMap[card.typeTag]} style={{ margin: 0, fontSize: 11 }}>{card.typeTag}</Tag>
                    </div>
                    {card.assignee ? (
                      <div className={styles.woAssignee}>
                        <Avatar size={20} style={{ background: card.assigneeColor, fontSize: 10 }}>{card.assigneeAvatar}</Avatar>
                        <span style={{ fontSize: 12 }}>{card.assignee}</span>
                      </div>
                    ) : (
                      <span style={{ fontSize: 11, color: '#8c8c8c' }}>{card.timeAgo}</span>
                    )}
                  </div>

                  {/* 操作按钮 */}
                  {col.key === 'pending' && (
                    <Button
                      block
                      size="small"
                      type={card.priority === 'urgent' ? 'primary' : 'default'}
                      icon={card.priority === 'urgent' ? <RobotOutlined /> : <UserOutlined />}
                      style={{ marginTop: 8 }}
                      onClick={(e) => { e.stopPropagation(); openDispatch(card) }}
                    >
                      {card.priority === 'urgent' ? 'AI智能派单' : '指定派单'}
                    </Button>
                  )}
                  {col.key === 'review' && (
                    <Button
                      block
                      size="small"
                      type="primary"
                      icon={<CheckOutlined />}
                      style={{ marginTop: 8, background: '#52c41a', borderColor: '#52c41a' }}
                      onClick={(e) => { e.stopPropagation() }}
                    >
                      现场验收
                    </Button>
                  )}
                </div>
              ))}
              {col.key === 'done' && col.count > col.cards.length && (
                <div className={styles.viewMore}>
                  查看全部{col.count}条已完成工单
                </div>
              )}
            </div>
          ))}
        </div>
      )}

      {/* 列表视图 */}
      {viewMode === 'list' && (
        <Card className={styles.listCard}>
          <Table
            dataSource={allCards}
            columns={listColumns}
            rowKey="id"
            pagination={{ pageSize: 10 }}
            size="middle"
          />
        </Card>
      )}

      {/* 统计图表 */}
      <div className={styles.chartRow}>
        <Card className={styles.chartCard} title="本月工单趋势">
          <Bar {...barConfig} />
        </Card>
        <Card className={styles.chartCard} title="故障类型分布">
          <Pie {...pieConfig} />
        </Card>
      </div>

      {/* 创建工单弹窗 */}
      <Modal
        title="创建工单"
        open={createModalOpen}
        onCancel={() => { setCreateModalOpen(false); form.resetFields() }}
        onOk={handleCreate}
        okText="创建并派单"
        confirmLoading={loading}
        width={600}
      >
        <Form form={form} layout="vertical">
          <Form.Item label="工单类型" name="type" rules={[{ required: true }]}>
            <Select options={[
              { value: 'FAULT', label: '故障维修' }, { value: 'PREVENTIVE', label: '预防维保' },
              { value: 'INSPECTION', label: '巡检异常' }, { value: 'TECHNICAL', label: '计划技改' },
            ]} />
          </Form.Item>
          <Form.Item label="关联设备" name="device" rules={[{ required: true }]}>
            <Select
              showSearch
              placeholder="请选择设备"
              optionFilterProp="label"
              options={equipmentList.map((eq: any) => ({
                value: eq.id,
                label: `${eq.name || '未知设备'} ${eq.equipmentCode || eq.code || ''}`,
              }))}
            />
          </Form.Item>
          <Form.Item label="故障/任务描述" name="desc" rules={[{ required: true }]}>
            <Input.TextArea rows={3} placeholder="详细描述故障现象或维护任务..." />
          </Form.Item>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
            <Form.Item label="优先级" name="priority">
              <Select options={[
                { value: 'urgent', label: '紧急（立即处理）' }, { value: 'high', label: '高（今日处理）' },
                { value: 'normal', label: '普通（48h内）' }, { value: 'low', label: '低（本周内）' },
              ]} />
            </Form.Item>
            <Form.Item label="指定维修人员" name="worker">
              <Select
                placeholder="请选择维修人员"
                options={[
                  { value: 'AI', label: 'AI智能匹配' },
                  ...technicianList.map((t: any) => ({
                    value: t.id,
                    label: `${t.name}（${t.team || '未分配'} · ${t.status === 'AVAILABLE' ? '空闲' : '忙碌'}）`,
                  })),
                ]}
              />
            </Form.Item>
          </div>
          <Form.Item label="预计完成时间" name="deadline">
            <Input type="datetime-local" />
          </Form.Item>
        </Form>
      </Modal>

      {/* AI智能派单弹窗 */}
      <Modal
        title="派单"
        open={dispatchModalOpen}
        onCancel={() => { setDispatchModalOpen(false); setSelectedTechnicianId(undefined) }}
        onOk={async () => {
          if (!selectedCard) return
          setDispatchLoading(true)
          try {
            const tech = selectedTechnicianId
              ? technicianList.find((t: any) => t.id === selectedTechnicianId)
              : technicianList[0]
            await dispatchFromFaultCase({
              faultCaseId: selectedCard.id,
              technicianId: tech?.id,
            })
            message.success(`已派单给${tech?.name || '可用技师'}，工单状态已更新`)
            setDispatchModalOpen(false)
            setSelectedTechnicianId(undefined)
            // 刷新列表
            const res = await faultCaseApi.list({})
            if (Array.isArray(res)) setCases(res)
          } catch (e: any) {
            message.error(e?.message || '派单失败，请重试')
          } finally {
            setDispatchLoading(false)
          }
        }}
        okText="确认派单"
        confirmLoading={dispatchLoading}
        width={480}
      >
        {technicianList.length === 0 ? (
          <Empty description="暂无可用技术人员" image={Empty.PRESENTED_IMAGE_SIMPLE} />
        ) : (
          <>
            <div style={{ fontSize: 13, color: '#8c8c8c', marginBottom: 12 }}>
              <ThunderboltOutlined /> 为工单 <strong>{selectedCard?.code}</strong> 指派技术人员
            </div>
            <Select
              style={{ width: '100%', marginBottom: 12 }}
              placeholder="请选择技术人员"
              value={selectedTechnicianId}
              onChange={setSelectedTechnicianId}
              options={technicianList.map((t: any) => ({
                value: t.id,
                label: `${t.name}（${t.team || '未分配'} · ${t.status === 'AVAILABLE' ? '空闲' : t.status === 'BUSY' ? '忙碌' : '离线'}）`,
              }))}
            />
            {(selectedTechnicianId ? technicianList.find((t: any) => t.id === selectedTechnicianId) : technicianList[0]) && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 10, padding: 10, background: '#f0f5ff', borderRadius: 8 }}>
                {(() => {
                  const tech = selectedTechnicianId
                    ? technicianList.find((t: any) => t.id === selectedTechnicianId)
                    : technicianList[0]
                  return (
                    <>
                      <Avatar style={{ background: tech?.status === 'AVAILABLE' ? '#52c41a' : '#faad14' }}>{tech?.name?.[0] || '技'}</Avatar>
                      <div>
                        <div style={{ fontWeight: 500 }}>
                          {tech?.name || '未知'}
                          {tech?.status === 'AVAILABLE' && <Tag color="green" style={{ fontSize: 11, marginLeft: 4 }}>空闲</Tag>}
                          {tech?.status === 'BUSY' && <Tag color="orange" style={{ fontSize: 11, marginLeft: 4 }}>忙碌</Tag>}
                        </div>
                        <div style={{ fontSize: 12, color: '#8c8c8c' }}>{tech?.team || ''} · {tech?.skills?.map((s: any) => s.name).join(', ') || '维修'}</div>
                      </div>
                    </>
                  )
                })()}
              </div>
            )}
          </>
        )}
      </Modal>

      {/* 工单详情弹窗 */}
      <Modal
        title={selectedCard ? `${selectedCard.code} · ${selectedCard.title}` : '工单详情'}
        open={detailModalOpen}
        onCancel={() => setDetailModalOpen(false)}
        footer={selectedCard ? (() => {
          const buttons = [<Button key="close" onClick={() => setDetailModalOpen(false)}>关闭</Button>]
          if (selectedCard.statusText === 'PENDING_DIAGNOSIS') {
            buttons.push(
              <Button key="dispatch" type="primary" icon={<RobotOutlined />}
                onClick={() => { setDetailModalOpen(false); openDispatch(selectedCard) }}>
                立即派单
              </Button>
            )
          }
          return buttons
        })() : null}
        width={640}
      >
        {selectedCard && (
          <div>
            <div className={styles.detailGrid}>
              <div className={styles.detailItem}>
                <div className={styles.detailLabel}>关联设备</div>
                <div className={styles.detailValue}>{selectedCard.device} · {selectedCard.zone}</div>
              </div>
              <div className={styles.detailItem}>
                <div className={styles.detailLabel}>工单编号</div>
                <div className={styles.detailValue} style={{ fontFamily: 'monospace' }}>{selectedCard.code}</div>
              </div>
            </div>
            {selectedCard.aiSuggestion && (
              <div className={styles.detailAi}>
                <div className={styles.detailAiTitle}><RobotOutlined /> AI诊断建议</div>
                <div>基于历史故障库分析，<strong>{selectedCard.aiSuggestion}</strong>，预计维修工时：4h。</div>
              </div>
            )}
            <div className={styles.detailInfo}>
              <div><span className={styles.detailLabel}>当前状态</span> <Tag color={priorityTagColorMap[selectedCard.priority]}>{selectedCard.priorityText}</Tag></div>
              <div><span className={styles.detailLabel}>上报时间</span> 2026-04-26 14:28</div>
              <div><span className={styles.detailLabel}>优先级</span> <Tag color={priorityTagColorMap[selectedCard.priority]}>{selectedCard.priorityText}</Tag></div>
            </div>
          </div>
        )}
      </Modal>
    </div>
  )
}

export default WorkOrderManagement
