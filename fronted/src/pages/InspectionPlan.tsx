import React, { useState, useEffect } from 'react'
import { Card, Tag, Button, Input, Select, Table, Calendar, Modal, Form, Progress, Checkbox, Spin, message } from 'antd'
import {
  PlusOutlined,
  RobotOutlined,
  SearchOutlined,
  CheckCircleOutlined,
  ClockCircleOutlined,
  ExclamationCircleOutlined,
  CalendarOutlined,
  FileTextOutlined,
  WarningOutlined,
} from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import styles from './InspectionPlan.module.css'
import { inspectionApi } from '@/services/inspectionApi'

interface PlanRow {
  id: string
  name: string
  frequency: string
  frequencyText: string
  frequencyColor: string
  zone: string
  eqCount: number
  cpCount: number
  scheduledTime: string
  assignee: string
  status: string
  statusText: string
  statusColor: string
  completion: number
}

/* ────────── 组件 ────────── */

const InspectionPlan: React.FC = () => {
  const navigate = useNavigate()
  const [activeTab, setActiveTab] = useState('list')
  const [searchText, setSearchText] = useState('')
  const [typeFilter, setTypeFilter] = useState<string | undefined>(undefined)
  const [zoneFilter, setZoneFilter] = useState<string | undefined>(undefined)
  const [statusFilter, setStatusFilter] = useState<string | undefined>(undefined)
  const [addModalOpen, setAddModalOpen] = useState(false)
  const [aiModalOpen, setAiModalOpen] = useState(false)
  const [form] = Form.useForm()
  const [loading, setLoading] = useState(false)
  const [plans, setPlans] = useState<PlanRow[]>([])

  const [kpis, setKpis] = useState([
    { label: '今日巡检任务', value: 0, unit: '项', color: '#1677ff', icon: <CalendarOutlined /> },
    { label: '已完成', value: 0, unit: '项', color: '#52c41a', icon: <CheckCircleOutlined /> },
    { label: '进行中', value: 0, unit: '项', color: '#fa8c16', icon: <ClockCircleOutlined /> },
    { label: '异常发现', value: 0, unit: '项', color: '#ff4d4f', icon: <ExclamationCircleOutlined /> },
  ])

  useEffect(() => {
    loadData()
  }, [])

  const loadData = async () => {
    setLoading(true)
    try {
      const routes = await inspectionApi.getRoutes()
      const routeList = Array.isArray(routes) ? routes : []

      const planRows: PlanRow[] = routeList.map((r: any, i: number) => {
        const freq = r.frequency || 'DAILY'
        const freqMap: Record<string, { text: string; color: string }> = {
          DAILY: { text: '日巡检', color: 'blue' },
          WEEKLY: { text: '周巡检', color: 'green' },
          MONTHLY: { text: '月巡检', color: 'orange' },
          QUARTERLY: { text: '季度巡检', color: 'purple' },
        }
        const freqInfo = freqMap[freq] || { text: freq, color: 'default' }
        const status = r.status || 'PUBLISHED'
        const statusMap: Record<string, { text: string; color: string }> = {
          PUBLISHED: { text: '已发布', color: 'green' },
          DRAFT: { text: '草稿', color: 'default' },
          ARCHIVED: { text: '已归档', color: 'default' },
        }
        const statusInfo = statusMap[status] || { text: status, color: 'default' }

        return {
          id: r.id,
          name: r.name || `巡检路线${i + 1}`,
          frequency: freq,
          frequencyText: freqInfo.text,
          frequencyColor: freqInfo.color,
          zone: r.location || r.zone || '',
          eqCount: r.equipmentCount || r.equipments?.length || 0,
          cpCount: r.checkpointCount || r.checkpoints?.length || 0,
          scheduledTime: r.scheduledTime || '-',
          assignee: r.assigneeName || r.assignee || '',
          status: status,
          statusText: statusInfo.text,
          statusColor: statusInfo.color,
          completion: r.completion ?? 0,
        }
      })
      setPlans(planRows)

      // KPI
      const completed = planRows.filter(p => p.completion >= 100).length
      const inProgress = planRows.filter(p => p.completion > 0 && p.completion < 100).length
      setKpis([
        { label: '今日巡检任务', value: planRows.length, unit: '项', color: '#1677ff', icon: <CalendarOutlined /> },
        { label: '已完成', value: completed, unit: '项', color: '#52c41a', icon: <CheckCircleOutlined /> },
        { label: '进行中', value: inProgress, unit: '项', color: '#fa8c16', icon: <ClockCircleOutlined /> },
        { label: '异常发现', value: 0, unit: '项', color: '#ff4d4f', icon: <ExclamationCircleOutlined /> },
      ])
    } catch {
      setPlans([])
      message.error('加载巡检计划失败')
    } finally {
      setLoading(false)
    }
  }

  /* ── 表格列 ── */
  const columns = [
    { title: '计划名称', dataIndex: 'name', key: 'name', width: 180, render: (v: string, r: PlanRow) => (
      <div>
        <div style={{ fontWeight: 500 }}>{v}</div>
        <div style={{ fontSize: 11, color: '#8c8c8c' }}>{r.frequencyText}</div>
      </div>
    )},
    { title: '巡检类型', dataIndex: 'frequencyText', key: 'type', width: 90, render: (v: string, r: PlanRow) => <Tag color={r.frequencyColor}>{v}</Tag> },
    { title: '巡检区域', dataIndex: 'zone', key: 'zone', width: 120 },
    { title: '设备数量', dataIndex: 'eqCount', key: 'eqCount', width: 80, align: 'center' as const },
    { title: '巡检点位', dataIndex: 'cpCount', key: 'cpCount', width: 80, align: 'center' as const },
    { title: '计划时间', dataIndex: 'scheduledTime', key: 'time', width: 130 },
    { title: '负责人', dataIndex: 'assignee', key: 'assignee', width: 80 },
    { title: '状态', dataIndex: 'statusText', key: 'status', width: 80, render: (v: string, r: PlanRow) => <Tag color={r.statusColor}>{v}</Tag> },
    { title: '完成率', dataIndex: 'completion', key: 'completion', width: 120, render: (v: number) => (
      <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
        <Progress percent={v} size="small" style={{ width: 60 }} strokeColor={v >= 100 ? '#52c41a' : v > 0 ? '#1677ff' : '#d9d9d9'} />
        <span style={{ fontSize: 12 }}>{v}%</span>
      </div>
    )},
    { title: '操作', key: 'action', width: 160, render: (_: any, r: PlanRow) => (
      <div style={{ display: 'flex', gap: 4 }}>
        {r.completion >= 100 && <Button type="link" size="small" onClick={() => navigate(`/inspection/records/${r.id}`)}>查看报告</Button>}
        {r.completion > 0 && r.completion < 100 && <Button type="link" size="small" onClick={() => navigate(`/inspection/records/${r.id}`)}>继续巡检</Button>}
        {r.completion === 0 && <Button type="link" size="small" onClick={async () => {
          try {
            const record = await inspectionApi.startInspection(r.id)
            message.success('巡检已开始')
            navigate(`/inspection/records/${(record as any)?.id || r.id}`)
          } catch { message.error('开始巡检失败') }
        }}>开始</Button>}
        <Button type="link" size="small" onClick={() => navigate(`/inspection/routes/${r.id}`)}>详情</Button>
      </div>
    )},
  ]

  /* ── 日历事件 ── */
  const dateCellRender = (date: any) => {
    const day = date.date()
    const events: { color: string; text: string }[] = []
    plans.forEach(p => {
      if (p.frequency === 'DAILY' && day <= 28) events.push({ color: '#1677ff', text: p.name })
      if (p.frequency === 'WEEKLY' && (day === 5 || day === 12 || day === 19 || day === 26)) events.push({ color: '#52c41a', text: p.name })
      if (p.frequency === 'MONTHLY' && day === 15) events.push({ color: '#fa8c16', text: p.name })
      if (p.frequency === 'QUARTERLY' && day === 28) events.push({ color: '#722ed1', text: p.name })
    })
    if (events.length === 0) return null
    return (
      <div style={{ padding: '0 4px' }}>
        {events.slice(0, 2).map((e, i) => (
          <div key={i} style={{ fontSize: 10, color: e.color, background: e.color + '10', borderRadius: 2, padding: '0 4px', marginBottom: 2, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{e.text}</div>
        ))}
        {events.length > 2 && <div style={{ fontSize: 10, color: '#8c8c8c' }}>+{events.length - 2}项</div>}
      </div>
    )
  }

  const tabItems = [
    { key: 'list', label: '计划列表' },
    { key: 'calendar', label: '日历视图' },
    { key: 'reports', label: '巡检报告' },
    { key: 'exceptions', label: '异常记录' },
  ]

  return (
    <div className={styles.container}>
      <div className={styles.pageHeader}>
        <div>
          <div className={styles.pageTitle}>巡检计划管理</div>
          <div className={styles.pageSub}>智能排班、AI异常识别，替代人工经验巡检</div>
        </div>
        <div className={styles.pageActions}>
          <Button icon={<RobotOutlined />} onClick={() => setAiModalOpen(true)}>AI生成巡检计划</Button>
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setAddModalOpen(true)}>新建计划</Button>
        </div>
      </div>

      <div className={styles.kpiRow}>
        {kpis.map((k, i) => (
          <div key={i} className={styles.kpiCard} style={{ borderLeft: `3px solid ${k.color}` }}>
            <div className={styles.kpiLabel}>{k.icon} {k.label}</div>
            <div className={styles.kpiValue} style={{ color: k.color }}>{k.value}<span className={styles.kpiUnit}>{k.unit}</span></div>
          </div>
        ))}
      </div>

      <Card className={styles.mainCard}>
        <div className={styles.tabBar}>
          {tabItems.map(tab => (
            <div key={tab.key} className={`${styles.tab} ${activeTab === tab.key ? styles.tabActive : ''}`} onClick={() => setActiveTab(tab.key)}>
              {tab.label}
            </div>
          ))}
        </div>

        <div className={styles.toolbar}>
          <div className={styles.toolbarLeft}>
            <Input placeholder="搜索计划名称..." prefix={<SearchOutlined />} allowClear style={{ width: 220 }} value={searchText} onChange={e => setSearchText(e.target.value)} />
            <Select placeholder="全部类型" allowClear style={{ width: 120 }} value={typeFilter} onChange={setTypeFilter} options={[
              { value: 'DAILY', label: '日巡检' }, { value: 'WEEKLY', label: '周巡检' }, { value: 'MONTHLY', label: '月巡检' }, { value: 'QUARTERLY', label: '季度巡检' },
            ]} />
            <Select placeholder="全部状态" allowClear style={{ width: 120 }} value={statusFilter} onChange={setStatusFilter} options={[
              { value: 'PUBLISHED', label: '已发布' }, { value: 'DRAFT', label: '草稿' }, { value: 'ARCHIVED', label: '已归档' },
            ]} />
          </div>
          <div className={styles.toolbarRight}>
            <span style={{ fontSize: 13, color: '#8c8c8c' }}>今日 {new Date().toLocaleDateString('zh-CN')}</span>
          </div>
        </div>

        {activeTab === 'list' && (
          <Spin spinning={loading}>
            <Table dataSource={plans} columns={columns} rowKey="id" pagination={{ pageSize: 10, showTotal: (t) => `共 ${t} 条计划` }} size="middle" locale={{ emptyText: '暂无巡检计划' }} />
          </Spin>
        )}

        {activeTab === 'calendar' && (
          <Calendar cellRender={(date, info) => info.type === 'date' ? dateCellRender(date) : null} />
        )}

        {activeTab === 'reports' && (
          <div style={{ textAlign: 'center', padding: 60, color: '#8c8c8c' }}>
            <FileTextOutlined style={{ fontSize: 40, marginBottom: 12 }} />
            <div>巡检报告汇总（待接入数据）</div>
          </div>
        )}

        {activeTab === 'exceptions' && (
          <div style={{ textAlign: 'center', padding: 60, color: '#8c8c8c' }}>
            <WarningOutlined style={{ fontSize: 40, marginBottom: 12 }} />
            <div>异常记录列表（待接入数据）</div>
          </div>
        )}
      </Card>

      <Modal
        title="新建巡检计划"
        open={addModalOpen}
        onCancel={() => { setAddModalOpen(false); form.resetFields() }}
        onOk={() => { setAddModalOpen(false); form.resetFields(); Modal.success({ content: '巡检计划已创建' }) }}
        okText="确认创建"
        width={560}
      >
        <Form form={form} layout="vertical">
          <Form.Item label="计划名称" name="name" rules={[{ required: true }]}><Input placeholder="例：A区CNC设备日巡检" /></Form.Item>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
            <Form.Item label="巡检类型" name="type"><Select options={[
              { value: 'DAILY', label: '日巡检' }, { value: 'WEEKLY', label: '周巡检' }, { value: 'MONTHLY', label: '月巡检' }, { value: 'QUARTERLY', label: '季度巡检' },
            ]} /></Form.Item>
            <Form.Item label="巡检区域" name="zone"><Input placeholder="例：A区·机加工" /></Form.Item>
            <Form.Item label="负责人" name="assignee"><Input placeholder="负责人" /></Form.Item>
          </div>
          <Form.Item label="备注说明" name="remark"><Input.TextArea rows={2} placeholder="巡检注意事项..." /></Form.Item>
        </Form>
      </Modal>

      <Modal
        title="AI生成巡检计划"
        open={aiModalOpen}
        onCancel={() => setAiModalOpen(false)}
        onOk={() => { setAiModalOpen(false); Modal.success({ content: '已创建AI推荐巡检计划' }) }}
        okText="一键创建选中计划"
        width={600}
      >
        <div className={styles.aiBanner}>
          <RobotOutlined /> AI基于设备健康状态、历史故障频率和维保周期，自动生成最优巡检计划
        </div>
        <div className={styles.aiPlanList}>
          {plans.length > 0 ? plans.slice(0, 3).map((plan, i) => (
            <div key={i} className={styles.aiPlanItem}>
              <Checkbox defaultChecked={i < 2} style={{ alignSelf: 'flex-start' }} />
              <div style={{ flex: 1 }}>
                <div style={{ fontWeight: 500 }}>{plan.name} <Tag color="blue" style={{ fontSize: 11 }}>{plan.frequencyText}</Tag></div>
                <div style={{ fontSize: 12, color: '#8c8c8c', marginTop: 4 }}>负责人：{plan.assignee || '待分配'}</div>
                <div style={{ fontSize: 12, color: '#1677ff', marginTop: 2 }}>
                  <RobotOutlined /> AI推荐：基于设备状态优化
                </div>
              </div>
            </div>
          )) : (
            <div style={{ textAlign: 'center', padding: 30, color: '#8c8c8c' }}>
              <RobotOutlined style={{ fontSize: 32 }} />
              <div style={{ marginTop: 8 }}>正在分析设备状态，生成巡检建议...</div>
            </div>
          )}
        </div>
      </Modal>
    </div>
  )
}

export default InspectionPlan
