import React, { useState, useEffect } from 'react'
import { Card, Tag, Button, Input, Select, Drawer, Progress, Table, Modal, Form, Spin, Upload, Empty, message } from 'antd'
import {
  SearchOutlined,
  PlusOutlined,
  ImportOutlined,
  ExportOutlined,
  EyeOutlined,
  EditOutlined,
  FilterOutlined,
  ToolOutlined,
  UploadOutlined,
  DownloadOutlined,
} from '@ant-design/icons'
import type { UploadFile } from 'antd/es/upload/interface'
import { useNavigate } from 'react-router-dom'
import styles from './EquipmentLedger.module.css'
import { equipmentApi, sensorDataApi } from '@/services/performanceApi'
import api from '@/services/api'
import SensorDataPanel from '@/components/SensorDataPanel'
import { useEquipmentTypeOptions } from '@/hooks/useEquipmentTypeOptions'

interface EquipmentRow {
  id: string
  code: string
  name: string
  model: string
  location: string
  status: string
  healthScore: number
  installDate: string
  manufacturer: string
  description: string
  equipmentType: string
}

/* ────────── 常量与辅助 ────────── */

const TAB_KEYS = [
  { key: 'info',   label: '基本信息' },
  { key: 'params', label: '运行参数' },
  { key: 'maint',  label: '维保历史' },
  { key: 'faults', label: '故障记录' },
  { key: 'parts',  label: '备件清单' },
  { key: 'sensor', label: '传感器实时' },
] as const

const PARAM_LABEL_MAP: Record<string, string> = {
  ratedPower: '额定功率', ratedVoltage: '额定电压', ratedCurrent: '额定电流',
  ratedSpeed: '额定转速', temperature: '温度', pressure: '压力',
  vibration: '振动', flowRate: '流量', speed: '转速', current: '电流',
  voltage: '电压', level: '液位', power: '功率', frequency: '频率',
  efficiency: '效率', torque: '扭矩', load: '负载', humidity: '湿度',
}

const maintTypeLabel = (type: string) => {
  const map: Record<string, string> = {
    PREVENTIVE: '预防性', CORRECTIVE: '纠正性', PREDICTIVE: '预测性',
    INSPECTION: '巡检', CALIBRATION: '校准',
  }
  return map[type] || type
}

const maintTypeColor = (type: string) => {
  const map: Record<string, string> = {
    PREVENTIVE: 'blue', CORRECTIVE: 'orange', PREDICTIVE: 'green',
    INSPECTION: 'cyan', CALIBRATION: 'purple',
  }
  return map[type] || 'default'
}

const severityLabel = (s: string) => {
  const map: Record<string, string> = { CRITICAL: '紧急', HIGH: '严重', MEDIUM: '中等', LOW: '轻微' }
  return map[s] || s
}

const severityColor = (s: string) => {
  const map: Record<string, string> = { CRITICAL: 'red', HIGH: 'orange', MEDIUM: 'gold', LOW: 'blue' }
  return map[s] || 'default'
}

const faultStatusLabel = (s: string) => {
  const map: Record<string, string> = { OPEN: '未解决', IN_PROGRESS: '处理中', RESOLVED: '已解决', CLOSED: '已关闭' }
  return map[s] || s
}

const ParamItem: React.FC<{ label: string; value: any; depth?: number }> = ({ label, value, depth = 0 }) => {
  if (value && typeof value === 'object' && !Array.isArray(value)) {
    return (
      <div style={{ paddingLeft: depth * 16 }}>
        {depth > 0 && <div className={styles.paramGroupTitle}>{PARAM_LABEL_MAP[label] || label}</div>}
        {Object.entries(value).map(([k, v]) => (
          <ParamItem key={k} label={k} value={v} depth={depth + 1} />
        ))}
      </div>
    )
  }
  return (
    <div className={styles.paramRow}>
      <span className={styles.paramLabel}>{PARAM_LABEL_MAP[label] || label}</span>
      <span className={styles.paramValue}>{String(value ?? '-')}</span>
    </div>
  )
}

/* ────────── 组件 ────────── */

const EquipmentLedger: React.FC = () => {
  const navigate = useNavigate()
  const { options: equipmentTypeOptions, equipmentTypeLabel } = useEquipmentTypeOptions()
  const [searchText, setSearchText] = useState('')
  const [statusFilter, setStatusFilter] = useState<string | undefined>(undefined)
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [selectedRow, setSelectedRow] = useState<EquipmentRow | null>(null)
  const [addModalOpen, setAddModalOpen] = useState(false)
  const [editModalOpen, setEditModalOpen] = useState(false)
  const [importModalOpen, setImportModalOpen] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [addForm] = Form.useForm()
  const [editForm] = Form.useForm()
  const [loading, setLoading] = useState(false)
  const [data, setData] = useState<EquipmentRow[]>([])
  const [fileList, setFileList] = useState<UploadFile[]>([])

  /* ── 标签页数据状态 ── */
  const [detailTab, setDetailTab] = useState<string>('info')
  const [techParams, setTechParams] = useState<Record<string, any> | null>(null)
  const [techParamsLoading, setTechParamsLoading] = useState(false)
  const [maintenanceRecords, setMaintenanceRecords] = useState<any[]>([])
  const [maintenanceLoading, setMaintenanceLoading] = useState(false)
  const [faultRecords, setFaultRecords] = useState<any[]>([])
  const [faultLoading, setFaultLoading] = useState(false)
  const [spareParts, setSpareParts] = useState<any[]>([])
  const [sparePartsLoading, setSparePartsLoading] = useState(false)
  const [loadedTabs, setLoadedTabs] = useState<Set<string>>(new Set())
  /* ── KPI ── */
  const [kpis, setKpis] = useState([
    { label: '设备总数', value: 0, unit: '台', color: '#1677ff' },
    { label: '运行中', value: 0, unit: '台', color: '#52c41a' },
    { label: '维修/停机', value: 0, unit: '台', color: '#fa8c16' },
    { label: '待报废', value: 0, unit: '台', color: '#ff4d4f' },
  ])

  useEffect(() => {
    loadData()
  }, [])

  const loadData = async () => {
    setLoading(true)
    try {
      const list = await equipmentApi.list()
      let rows: EquipmentRow[] = (Array.isArray(list) ? list : []).map((eq: any) => ({
        id: eq.id,
        code: eq.equipmentCode || eq.code || '',
        name: eq.name || '',
        model: eq.model || '',
        location: eq.location || '',
        status: eq.status || 'normal',
        healthScore: eq.healthScore ?? (eq.faultCount !== undefined ? Math.max(0, 100 - (eq.faultCount || 0) * 10) : 0),
        installDate: eq.purchaseDate || '',
        manufacturer: eq.manufacturer || '',
        description: eq.description || '',
        equipmentType: eq.equipmentType || 'DEFAULT',
      }))

      // 从传感器服务获取真实健康评分（与SensorDataPanel数据源一致）
      try {
        const healthScores = await Promise.all(
          rows.map(async (r) => {
            try {
              const res = await sensorDataApi.getHealthScore(r.id) as any
              return { id: r.id, score: res?.score ?? res?.healthScore ?? null }
            } catch { return { id: r.id, score: null } }
          })
        )
        const healthMap = new Map<string, number | null>()
        healthScores.forEach(h => healthMap.set(h.id, h.score))
        rows = rows.map(r => {
          const realScore = healthMap.get(r.id)
          return realScore != null ? { ...r, healthScore: realScore } : r
        })
      } catch {
        // 健康评分获取失败时保留原始计算值
      }

      setData(rows)

      // 计算KPI
      const total = rows.length
      const running = rows.filter(r => r.status === 'normal').length
      const fault = rows.filter(r => r.status === 'fault' || r.status === 'warning').length
      setKpis([
        { label: '设备总数', value: total, unit: '台', color: '#1677ff' },
        { label: '运行中', value: running, unit: '台', color: '#52c41a' },
        { label: '维修/停机', value: fault, unit: '台', color: '#fa8c16' },
        { label: '待报废', value: 0, unit: '台', color: '#ff4d4f' },
      ])
    } catch {
      setData([])
      message.error('加载设备台账失败')
    } finally {
      setLoading(false)
    }
  }

  /* ── 新增设备 ── */
  const handleAdd = async () => {
    try {
      const values = await addForm.validateFields()
      setSubmitting(true)
      await equipmentApi.create({
        name: values.name,
        equipmentCode: values.code,
        equipmentType: values.equipmentType,
        model: values.model,
        manufacturer: values.manufacturer,
        location: values.location,
        description: values.description,
        status: 'normal',
      })
      message.success('设备新增成功')
      setAddModalOpen(false)
      addForm.resetFields()
      loadData()
    } catch (err: any) {
      if (err?.errorFields) return
      message.error(err?.message || '新增设备失败')
    } finally {
      setSubmitting(false)
    }
  }

  /* ── 编辑设备 ── */
  const handleEdit = async () => {
    if (!selectedRow) return
    try {
      const values = await editForm.validateFields()
      setSubmitting(true)
      await equipmentApi.update(selectedRow.id, {
        name: values.name,
        equipmentCode: values.code,
        equipmentType: values.equipmentType,
        model: values.model,
        manufacturer: values.manufacturer,
        location: values.location,
        description: values.description,
        status: values.status,
      })
      message.success('设备更新成功')
      setEditModalOpen(false)
      editForm.resetFields()
      loadData()
    } catch (err: any) {
      if (err?.errorFields) return
      message.error(err?.message || '更新设备失败')
    } finally {
      setSubmitting(false)
    }
  }

  /* ── 导入设备 ── */
  const handleImport = async () => {
    if (fileList.length === 0) { message.warning('请选择要导入的Excel文件'); return }
    const file = fileList[0].originFileObj
    if (!file) { message.error('文件获取失败'); return }
    setSubmitting(true)
    try {
      const result = await equipmentApi.importFromExcel(file) as any
      message.success(`导入完成：成功${result?.successCount ?? 0}条，失败${result?.failCount ?? 0}条`)
      setImportModalOpen(false)
      setFileList([])
      loadData()
    } catch (err: any) {
      message.error(err?.message || '导入失败')
    } finally {
      setSubmitting(false)
    }
  }

  /* ── 下载模板 ── */
  const handleDownloadTemplate = async () => {
    try {
      const blob = await equipmentApi.downloadTemplate()
      const url = window.URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = '设备台账导入模板.xlsx'
      document.body.appendChild(a)
      a.click()
      window.URL.revokeObjectURL(url)
      document.body.removeChild(a)
    } catch {
      message.error('下载模板失败')
    }
  }

  /* ── 状态映射 ── */
  const statusMap: Record<string, { text: string; color: string }> = {
    normal: { text: '运行中', color: 'green' },
    warning: { text: '预警', color: 'orange' },
    fault: { text: '故障停机', color: 'red' },
    standby: { text: '待机', color: 'default' },
  }

  const healthColor = (score: number) => score >= 80 ? '#52c41a' : score >= 60 ? '#faad14' : '#ff4d4f'

  /* ── 表格列 ── */
  const columns = [
    { title: '设备编号', dataIndex: 'code', key: 'code', width: 130, render: (v: string) => <span style={{ fontFamily: 'monospace', color: '#1677ff', fontWeight: 500 }}>{v}</span> },
    { title: '设备名称', dataIndex: 'name', key: 'name', width: 160, render: (v: string) => <span style={{ fontWeight: 500 }}>{v}</span> },
    { title: '设备类型', dataIndex: 'equipmentType', key: 'equipmentType', width: 110, render: (v: string) => <Tag>{equipmentTypeLabel(v || 'DEFAULT')}</Tag> },
    { title: '型号规格', dataIndex: 'model', key: 'model', width: 140 },
    { title: '所在区域', dataIndex: 'location', key: 'location', width: 120 },
    { title: '状态', dataIndex: 'status', key: 'status', width: 100, render: (v: string) => {
      const s = statusMap[v] || { text: v, color: 'default' }
      return <Tag color={s.color}>{s.text}</Tag>
    }},
    { title: '健康评分', dataIndex: 'healthScore', key: 'health', width: 140, render: (v: number) => (
      <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
        <Progress percent={v} showInfo={false} size="small" strokeColor={healthColor(v)} style={{ width: 60 }} />
        <span style={{ fontSize: 12, color: healthColor(v), fontWeight: 600 }}>{v}</span>
      </div>
    )},
    { title: '投产日期', dataIndex: 'installDate', key: 'installDate', width: 110, render: (v: string) => <span style={{ fontSize: 12 }}>{v}</span> },
    { title: '操作', key: 'action', width: 200, render: (_: any, r: EquipmentRow) => (
      <div style={{ display: 'flex', gap: 4 }}>
        <Button type="link" size="small" icon={<EyeOutlined />} onClick={() => { setSelectedRow(r); setDrawerOpen(true) }}>详情</Button>
        <Button type="link" size="small" icon={<EditOutlined />} onClick={() => {
          setSelectedRow(r)
          editForm.setFieldsValue({
            name: r.name, code: r.code, model: r.model,
            manufacturer: r.manufacturer, location: r.location,
            description: r.description, status: r.status,
            equipmentType: r.equipmentType || 'DEFAULT',
          })
          setEditModalOpen(true)
        }}>编辑</Button>
        {r.status === 'fault' && <Button type="link" size="small" danger icon={<ToolOutlined />} onClick={() => navigate('/work-order')}>派单</Button>}
      </div>
    )},
  ]

  /* ── 标签页数据加载 ── */
  const markTabLoaded = (tabKey: string) => {
    setLoadedTabs(prev => new Set(prev).add(tabKey))
  }

  const loadTabData = async (tabKey: string) => {
    if (!selectedRow) return
    if (loadedTabs.has(tabKey)) return

    switch (tabKey) {
      case 'params':
        setTechParamsLoading(true)
        try {
          const detail = await equipmentApi.get(selectedRow.id) as any
          setTechParams(detail?.technicalParams ?? null)
          markTabLoaded('params')
        } catch { setTechParams(null) }
        finally { setTechParamsLoading(false) }
        break

      case 'maint':
        setMaintenanceLoading(true)
        try {
          const res = await api.get('/maintenance-records', { params: { equipmentId: selectedRow.id } })
          setMaintenanceRecords(Array.isArray(res) ? res : [])
          markTabLoaded('maint')
        } catch { setMaintenanceRecords([]) }
        finally { setMaintenanceLoading(false) }
        break

      case 'faults':
        setFaultLoading(true)
        try {
          const res = await api.get('/equipment-faults', { params: { equipmentId: selectedRow.id } })
          setFaultRecords(Array.isArray(res) ? res : [])
          markTabLoaded('faults')
        } catch { setFaultRecords([]) }
        finally { setFaultLoading(false) }
        break

      case 'parts':
        setSparePartsLoading(true)
        try {
          const res = await api.get('/spare-parts', { params: { equipmentId: selectedRow.id } })
          setSpareParts(Array.isArray(res) ? res : [])
          markTabLoaded('parts')
        } catch { setSpareParts([]) }
        finally { setSparePartsLoading(false) }
        break

      case 'sensor':
        markTabLoaded('sensor')
        break
    }
  }

  // 切换设备时重置标签页数据
  useEffect(() => {
    if (selectedRow) {
      setTechParams(null)
      setMaintenanceRecords([])
      setFaultRecords([])
      setSpareParts([])
      setLoadedTabs(new Set())
      loadTabData(detailTab)
    }
  }, [selectedRow?.id])

  // 切换标签页时加载数据
  useEffect(() => {
    if (selectedRow && !loadedTabs.has(detailTab)) {
      loadTabData(detailTab)
    }
  }, [detailTab])

  const infoItems = selectedRow ? [
    { label: '设备编号', value: selectedRow.code },
    { label: '设备名称', value: selectedRow.name },
    { label: '设备类型', value: equipmentTypeLabel(selectedRow.equipmentType || 'DEFAULT') },
    { label: '型号规格', value: selectedRow.model },
    { label: '品牌厂商', value: selectedRow.manufacturer },
    { label: '所在区域', value: selectedRow.location },
    { label: '投产日期', value: selectedRow.installDate },
    { label: '健康评分', value: `${selectedRow.healthScore}分` },
    { label: '状态', value: (statusMap[selectedRow.status] || { text: selectedRow.status }).text },
    { label: '备注', value: selectedRow.description || '-' },
  ] : []

  // 前端筛选
  const filteredData = data.filter(r => {
    const matchSearch = !searchText ||
      r.name.toLowerCase().includes(searchText.toLowerCase()) ||
      r.code.toLowerCase().includes(searchText.toLowerCase()) ||
      r.model.toLowerCase().includes(searchText.toLowerCase())
    const matchStatus = !statusFilter || r.status === statusFilter
    return matchSearch && matchStatus
  })

  return (
    <div className={styles.container}>
      <div className={styles.pageHeader}>
        <div>
          <div className={styles.pageTitle}>设备台账管理</div>
          <div className={styles.pageSub}>一物一档，全生命周期数字化建档与追溯</div>
        </div>
        <div className={styles.pageActions}>
          <Button icon={<ImportOutlined />} onClick={() => setImportModalOpen(true)}>批量导入</Button>
          <Button icon={<ExportOutlined />}>导出台账</Button>
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setAddModalOpen(true)}>新增设备</Button>
        </div>
      </div>

      <div className={styles.kpiRow}>
        {kpis.map((k, i) => (
          <div key={i} className={styles.kpiCard} style={{ borderLeft: `3px solid ${k.color}` }}>
            <div className={styles.kpiLabel}>{k.label}</div>
            <div className={styles.kpiValue} style={{ color: k.color }}>{k.value}<span className={styles.kpiUnit}>{k.unit}</span></div>
          </div>
        ))}
      </div>

      <Card className={styles.mainCard}>
        <div className={styles.toolbar}>
          <div className={styles.toolbarLeft}>
            <Input placeholder="搜索设备名称/编号/型号..." prefix={<SearchOutlined />} allowClear style={{ width: 240 }} value={searchText} onChange={e => setSearchText(e.target.value)} />
            <Select placeholder="全部状态" allowClear style={{ width: 140 }} value={statusFilter} onChange={setStatusFilter} options={[
              { value: 'normal', label: '运行中' }, { value: 'warning', label: '预警' }, { value: 'fault', label: '故障停机' },
            ]} />
          </div>
          <div className={styles.toolbarRight}>
            <Button size="small" icon={<FilterOutlined />}>高级筛选</Button>
          </div>
        </div>

        <Spin spinning={loading}>
          <Table
            dataSource={filteredData}
            columns={columns}
            rowKey="id"
            pagination={{ pageSize: 10, showTotal: (t) => `共 ${t} 台设备`, showSizeChanger: true }}
            size="middle"
            locale={{ emptyText: '暂无设备数据' }}
            onRow={(r) => ({ onClick: () => { setSelectedRow(r as EquipmentRow); setDrawerOpen(true) }, style: { cursor: 'pointer' } })}
          />
        </Spin>
      </Card>

      <Drawer
        open={drawerOpen}
        onClose={() => setDrawerOpen(false)}
        width={680}
        title={selectedRow ? (
          <div>
            <div style={{ fontSize: 16, fontWeight: 600 }}>{selectedRow.name} · {selectedRow.code}</div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginTop: 4 }}>
              <Tag color={(statusMap[selectedRow.status] || { color: 'default' }).color}>{(statusMap[selectedRow.status] || { text: selectedRow.status }).text}</Tag>
              <span style={{ fontSize: 12, color: '#8c8c8c' }}>健康评分：<strong style={{ color: healthColor(selectedRow.healthScore) }}>{selectedRow.healthScore}分</strong></span>
            </div>
          </div>
        ) : '设备详情'}
        extra={<Button size="small" type="primary" icon={<EditOutlined />} onClick={() => {
          if (!selectedRow) return
          editForm.setFieldsValue({
            name: selectedRow.name, code: selectedRow.code, model: selectedRow.model,
            manufacturer: selectedRow.manufacturer, location: selectedRow.location,
            description: selectedRow.description, status: selectedRow.status,
            equipmentType: selectedRow.equipmentType || 'DEFAULT',
          })
          setEditModalOpen(true)
        }}>编辑</Button>}
      >
        {selectedRow && (
          <div>
            <div className={styles.drawerTabs}>
              {TAB_KEYS.map(({ key, label }) => (
                <div key={key} className={`${styles.drawerTab} ${detailTab === key ? styles.drawerTabActive : ''}`} onClick={() => setDetailTab(key)}>
                  {label}
                </div>
              ))}
            </div>

            {detailTab === 'info' && (
              <div className={styles.infoGrid}>
                {infoItems.map((item, i) => (
                  <div key={i} className={styles.infoItem}>
                    <span className={styles.infoLabel}>{item.label}</span>
                    <span className={styles.infoValue}>{item.value}</span>
                  </div>
                ))}
              </div>
            )}

            {detailTab === 'params' && (
              <Spin spinning={techParamsLoading}>
                {techParams && Object.keys(techParams).length > 0 ? (
                  <div className={styles.paramsGrid}>
                    {Object.entries(techParams).map(([key, value]) => (
                      <ParamItem key={key} label={key} value={value} />
                    ))}
                  </div>
                ) : !techParamsLoading ? (
                  <Empty description="暂无运行参数数据" />
                ) : null}
              </Spin>
            )}

            {detailTab === 'maint' && (
              <Spin spinning={maintenanceLoading}>
                {maintenanceRecords.length > 0 ? (
                  <div className={styles.recordList}>
                    {maintenanceRecords.map(record => (
                      <div key={record.id} className={styles.recordCard}>
                        <div className={styles.recordHeader}>
                          <span className={styles.recordTitle}>{record.title}</span>
                          <Tag color={maintTypeColor(record.maintenanceType)}>{maintTypeLabel(record.maintenanceType)}</Tag>
                          <Tag color={record.status === 'COMPLETED' ? 'green' : 'blue'}>{record.status === 'COMPLETED' ? '已完成' : '进行中'}</Tag>
                        </div>
                        <div className={styles.recordMeta}>
                          <span>日期：{record.maintenanceDate || '-'}</span>
                          <span>技师：{record.technician || '-'}</span>
                          {record.cost && <span>费用：¥{record.cost}</span>}
                        </div>
                        {record.description && <div className={styles.recordDesc}>{record.description}</div>}
                      </div>
                    ))}
                  </div>
                ) : !maintenanceLoading ? (
                  <Empty description="暂无维保记录" />
                ) : null}
              </Spin>
            )}

            {detailTab === 'faults' && (
              <Spin spinning={faultLoading}>
                {faultRecords.length > 0 ? (
                  <div className={styles.recordList}>
                    {faultRecords.map(fault => (
                      <div key={fault.id} className={styles.recordCard}>
                        <div className={styles.recordHeader}>
                          <span className={styles.recordTitle}>{fault.title}</span>
                          <Tag color={severityColor(fault.severity)}>{severityLabel(fault.severity)}</Tag>
                          <Tag color={fault.status === 'RESOLVED' ? 'green' : fault.status === 'OPEN' ? 'red' : 'orange'}>{faultStatusLabel(fault.status)}</Tag>
                        </div>
                        <div className={styles.recordMeta}>
                          <span>类型：{fault.faultType || '-'}</span>
                          <span>发生时间：{fault.occurredAt || '-'}</span>
                          {fault.resolvedAt && <span>解决时间：{fault.resolvedAt}</span>}
                        </div>
                        {fault.description && <div className={styles.recordDesc}>{fault.description}</div>}
                        {fault.solution && (
                          <div className={styles.recordSolution}>
                            <span className={styles.solutionLabel}>解决方案：</span>{fault.solution}
                          </div>
                        )}
                      </div>
                    ))}
                  </div>
                ) : !faultLoading ? (
                  <Empty description="暂无故障记录" />
                ) : null}
              </Spin>
            )}

            {detailTab === 'parts' && (
              <Spin spinning={sparePartsLoading}>
                {spareParts.length > 0 ? (
                  <div className={styles.partsTable}>
                    <div className={styles.partsTableHeader}>
                      <span style={{ flex: 2 }}>名称/编号</span>
                      <span style={{ flex: 1 }}>供应商</span>
                      <span style={{ flex: 1, textAlign: 'right' }}>单价</span>
                      <span style={{ flex: 1, textAlign: 'center' }}>库存</span>
                      <span style={{ flex: 1, textAlign: 'center' }}>最低量</span>
                      <span style={{ flex: 1, textAlign: 'center' }}>状态</span>
                    </div>
                    {spareParts.map(part => {
                      const isLow = part.stockQuantity <= (part.minQuantity || 0)
                      return (
                        <div key={part.id} className={styles.partsTableRow}>
                          <span style={{ flex: 2 }}>
                            <div style={{ fontWeight: 500 }}>{part.name}</div>
                            <div style={{ fontSize: 11, color: '#8c8c8c' }}>{part.partNumber || '-'}</div>
                          </span>
                          <span style={{ flex: 1 }}>{part.supplier || '-'}</span>
                          <span style={{ flex: 1, textAlign: 'right' }}>{part.price ? `¥${part.price}` : '-'}</span>
                          <span style={{ flex: 1, textAlign: 'center', color: isLow ? '#ff4d4f' : undefined, fontWeight: isLow ? 600 : undefined }}>
                            {part.stockQuantity ?? 0}
                          </span>
                          <span style={{ flex: 1, textAlign: 'center' }}>{part.minQuantity ?? '-'}</span>
                          <span style={{ flex: 1, textAlign: 'center' }}>
                            <Tag color={isLow ? 'red' : 'green'} style={{ fontSize: 11 }}>{isLow ? '库存不足' : '正常'}</Tag>
                          </span>
                        </div>
                      )
                    })}
                  </div>
                ) : !sparePartsLoading ? (
                  <Empty description="暂无备件数据" />
                ) : null}
              </Spin>
            )}

            {detailTab === 'sensor' && (
              <SensorDataPanel equipmentId={selectedRow.id} equipmentName={selectedRow.name} />
            )}
          </div>
        )}
      </Drawer>

      {/* 新增设备弹窗 */}
      <Modal
        title="新增设备"
        open={addModalOpen}
        onCancel={() => { setAddModalOpen(false); addForm.resetFields() }}
        onOk={handleAdd}
        confirmLoading={submitting}
        okText="确认新增"
        width={640}
      >
        <Form form={addForm} layout="vertical">
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
            <Form.Item label="设备名称" name="name" rules={[{ required: true, message: '请输入设备名称' }]}><Input placeholder="例：CNC加工中心" /></Form.Item>
            <Form.Item label="设备编号" name="code" rules={[{ required: true, message: '请输入设备编号' }]}><Input placeholder="自动生成，可修改" /></Form.Item>
            <Form.Item label="设备类型" name="equipmentType"><Select placeholder="请选择设备类型" options={equipmentTypeOptions} allowClear /></Form.Item>
            <Form.Item label="型号规格" name="model"><Input placeholder="例：HAAS VF-4" /></Form.Item>
            <Form.Item label="品牌厂商" name="manufacturer"><Input placeholder="例：HAAS Automation" /></Form.Item>
            <Form.Item label="所在区域" name="location"><Input placeholder="例：A区·机加工" /></Form.Item>
            <Form.Item label="备注说明" name="description"><Input.TextArea rows={2} placeholder="设备特殊说明..." /></Form.Item>
          </div>
        </Form>
      </Modal>

      {/* 编辑设备弹窗 */}
      <Modal
        title="编辑设备"
        open={editModalOpen}
        onCancel={() => { setEditModalOpen(false); editForm.resetFields() }}
        onOk={handleEdit}
        confirmLoading={submitting}
        okText="保存修改"
        width={640}
      >
        <Form form={editForm} layout="vertical">
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
            <Form.Item label="设备名称" name="name" rules={[{ required: true, message: '请输入设备名称' }]}><Input /></Form.Item>
            <Form.Item label="设备编号" name="code" rules={[{ required: true, message: '请输入设备编号' }]}><Input /></Form.Item>
            <Form.Item label="设备类型" name="equipmentType"><Select placeholder="请选择设备类型" options={equipmentTypeOptions} allowClear /></Form.Item>
            <Form.Item label="型号规格" name="model"><Input /></Form.Item>
            <Form.Item label="品牌厂商" name="manufacturer"><Input /></Form.Item>
            <Form.Item label="所在区域" name="location"><Input /></Form.Item>
            <Form.Item label="状态" name="status"><Select options={[
              { value: 'normal', label: '运行中' }, { value: 'warning', label: '预警' }, { value: 'fault', label: '故障停机' }, { value: 'standby', label: '待机' },
            ]} /></Form.Item>
            <Form.Item label="备注说明" name="description" style={{ gridColumn: '1 / -1' }}><Input.TextArea rows={2} /></Form.Item>
          </div>
        </Form>
      </Modal>

      {/* 批量导入弹窗 */}
      <Modal
        title="批量导入设备台账"
        open={importModalOpen}
        onCancel={() => { setImportModalOpen(false); setFileList([]) }}
        footer={[
          <Button key="cancel" onClick={() => { setImportModalOpen(false); setFileList([]) }}>取消</Button>,
          <Button key="template" icon={<DownloadOutlined />} onClick={handleDownloadTemplate}>下载模板</Button>,
          <Button key="import" type="primary" loading={submitting} onClick={handleImport} disabled={fileList.length === 0}>开始导入</Button>,
        ]}
        width={480}
      >
        <div style={{ textAlign: 'center', padding: '20px 0' }}>
          <Upload
            beforeUpload={(file) => { const f = file as unknown as UploadFile; f.originFileObj = file; setFileList([f]); return false }}
            onRemove={() => setFileList([])}
            fileList={fileList}
            accept=".xlsx,.xls"
            maxCount={1}
          >
            <div className={styles.uploadArea}>
              <UploadOutlined style={{ fontSize: 32, color: '#bfbfbf' }} />
              <div style={{ marginTop: 8, fontSize: 13, color: '#8c8c8c' }}>点击或拖拽Excel文件到此区域</div>
              <div style={{ fontSize: 12, color: '#bfbfbf', marginTop: 4 }}>支持 .xlsx / .xls 格式，最大10MB</div>
            </div>
          </Upload>
        </div>
      </Modal>
    </div>
  )
}

export default EquipmentLedger
