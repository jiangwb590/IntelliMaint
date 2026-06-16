import React, { useState, useEffect, useMemo } from 'react'
import { Card, Tag, Button, Select, Progress, Timeline, Modal, Avatar, Spin, Empty, message } from 'antd'
import {
  RobotOutlined,
  ReloadOutlined,
  ThunderboltOutlined,
  WarningOutlined,
  SafetyCertificateOutlined,
  AimOutlined,
  RightOutlined,
  CheckCircleOutlined,
  ToolOutlined,
  LineChartOutlined,
  ExclamationCircleOutlined,
} from '@ant-design/icons'
import { Line } from '@ant-design/charts'
import { useNavigate } from 'react-router-dom'
import styles from './PredictiveMaintenance.module.css'
import { performanceApi, sensorDataApi } from '@/services/performanceApi'
import { equipmentApi } from '@/services/equipmentApi'
import { predictionApi } from '@/services/predictionApi'
import { getPendingTasks, getTechnicians, dispatchFromFaultCase } from '@/services/schedulingApi'
import { faultCaseApi } from '@/services/faultCaseApi'

/* ────────── 类型定义 ────────── */

interface DeviceRisk {
  id: string
  name: string
  code: string
  zone: string
  healthScore: number
  riskLevel: 'high' | 'medium' | 'healthy'
  riskTag: string
  riskColor: string
  aiDiagnosis?: string
  aiDetail?: string
}

interface MaintenanceRec {
  date: string
  day: string
  device: string
  action: string
  hours: string
  priority: string
  color: string
}

/* ────────── 辅助函数 ────────── */

const mapHealthToRiskLevel = (score: number): 'high' | 'medium' | 'healthy' => {
  if (score < 60) return 'high'
  if (score < 80) return 'medium'
  return 'healthy'
}

const riskLevelToTag = (level: string) => {
  if (level === 'high') return { tag: '危险', color: '#ff4d4f' }
  if (level === 'medium') return { tag: '注意', color: '#fa8c16' }
  return { tag: '健康', color: '#52c41a' }
}

const healthColor = (score: number) => score >= 80 ? '#52c41a' : score >= 60 ? '#faad14' : '#ff4d4f'

/* ────────── 组件 ────────── */

const PredictiveMaintenance: React.FC = () => {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [diagnosing, setDiagnosing] = useState(false)
  const [devices, setDevices] = useState<DeviceRisk[]>([])
  const [selectedDevice, setSelectedDevice] = useState<DeviceRisk | null>(null)
  const [zoneFilter, setZoneFilter] = useState<string | undefined>(undefined)
  const [sortMode, setSortMode] = useState('risk')
  const [dispatchModalOpen, setDispatchModalOpen] = useState(false)
  const [selectedTechnicianId, setSelectedTechnicianId] = useState<string | undefined>(undefined)
  const [dispatchLoading, setDispatchLoading] = useState(false)
  const [kpis, setKpis] = useState<{ label: string; value: number; unit: string; color: string; icon: React.ReactNode }[]>([])
  const [trendData, setTrendData] = useState<{ date: string; value: number; type: string }[]>([])
  const [recommendations, setRecommendations] = useState<MaintenanceRec[]>([])
  const [technicianList, setTechnicianList] = useState<any[]>([])
  const [modelReadiness, setModelReadiness] = useState<any>(null)
  // 区域选项从设备数据动态提取
  const zoneOptions = useMemo(() => {
    const zones = [...new Set(devices.map(d => d.zone).filter(Boolean))]
    return [
      { value: 'all', label: '全部区域' },
      ...zones.map(z => ({ value: z, label: z })),
    ]
  }, [devices])

  useEffect(() => {
    loadAllData()
  }, [])

  // 选中设备时加载趋势数据
  useEffect(() => {
    if (selectedDevice) {
      loadTrendData(selectedDevice.id)
    }
  }, [selectedDevice?.id])

  const loadAllData = async () => {
    setLoading(true)
    try {
      const [equipRes, statsRes, tasksRes, techRes] = await Promise.allSettled([
        equipmentApi.list(),
        performanceApi.getStats('week'),
        getPendingTasks(),
        getTechnicians(),
      ])

      // 设备列表
      const equipList = (equipRes.status === 'fulfilled' ? equipRes.value : []) as any[]
      let baseDevices: DeviceRisk[] = (Array.isArray(equipList) ? equipList : []).map((eq: any) => {
        const score = eq.healthScore ?? 0
        const riskLevel = mapHealthToRiskLevel(score)
        const { tag, color } = riskLevelToTag(riskLevel)
        return {
          id: eq.id,
          name: eq.name || '未知设备',
          code: eq.equipmentCode || eq.code || '',
          zone: eq.location || '',
          healthScore: score,
          riskLevel,
          riskTag: tag,
          riskColor: color,
          aiDiagnosis: riskLevel !== 'healthy' ? (eq.status === 'MAINTENANCE' ? '维护中' : '需关注') : undefined,
          aiDetail: riskLevel !== 'healthy' ? `健康评分 ${score}，建议安排检查` : undefined,
        }
      })

      // 从传感器服务获取真实健康评分（与SensorDataPanel数据源一致）
      try {
        const healthScores = await Promise.all(
          baseDevices.map(async (d) => {
            try {
              const res = await sensorDataApi.getHealthScore(d.id) as any
              return { id: d.id, score: res?.score ?? res?.healthScore ?? null }
            } catch { return { id: d.id, score: null } }
          })
        )
        const healthMap = new Map<string, number | null>()
        healthScores.forEach(h => healthMap.set(h.id, h.score))
        baseDevices = baseDevices.map(d => {
          const realScore = healthMap.get(d.id)
          if (realScore != null) {
            const riskLevel = mapHealthToRiskLevel(realScore)
            const { tag, color } = riskLevelToTag(riskLevel)
            return {
              ...d,
              healthScore: realScore,
              riskLevel,
              riskTag: tag,
              riskColor: color,
              aiDiagnosis: riskLevel !== 'healthy' ? (d.aiDiagnosis || '需关注') : undefined,
              aiDetail: riskLevel !== 'healthy' ? `健康评分 ${realScore}，建议安排检查` : undefined,
            }
          }
          return d
        })
      } catch {
        // 健康评分获取失败时保留原始值
      }

      setDevices(baseDevices)
      if (baseDevices.length > 0 && !selectedDevice) {
        setSelectedDevice(baseDevices.find(d => d.riskLevel !== 'healthy') || baseDevices[0])
      }

      // KPI
      const stats = (statsRes.status === 'fulfilled' ? statsRes.value : null) as any
      const highRisk = baseDevices.filter(d => d.riskLevel === 'high').length
      const mediumRisk = baseDevices.filter(d => d.riskLevel === 'medium').length

      // 尝试从预测统计获取更准确的KPI
      let predictedFaults = stats?.predictedFaults ?? 0
      let predictionAccuracy = stats?.predictionAccuracy ?? 0
      try {
        const predStats = await predictionApi.getStatistics() as any
        if (predStats) {
          predictedFaults = predStats.totalPredictions ?? predictedFaults
          predictionAccuracy = predStats.accuracy ?? predictionAccuracy
        }
      } catch { /* 降级使用 performanceApi 数据 */ }

      // 获取模型就绪状态（冷启动）
      try {
        const readiness = await predictionApi.getModelReadiness() as any
        if (readiness) {
          setModelReadiness(readiness)
        }
      } catch { /* 降级不展示模型状态 */ }

      setKpis([
        { label: '高风险设备', value: highRisk, unit: '台', color: '#ff4d4f', icon: <WarningOutlined /> },
        { label: '中风险设备', value: mediumRisk, unit: '台', color: '#fa8c16', icon: <ExclamationCircleOutlined /> },
        { label: '本月拦截故障', value: predictedFaults, unit: '次', color: '#52c41a', icon: <SafetyCertificateOutlined /> },
        { label: '预测准确率', value: predictionAccuracy, unit: '%', color: '#1677ff', icon: <AimOutlined /> },
      ])

      // 维保推荐 - 从 pending tasks 转换
      const tasks = (tasksRes.status === 'fulfilled' ? tasksRes.value : []) as any[]
      const recList: MaintenanceRec[] = (Array.isArray(tasks) ? tasks : []).slice(0, 5).map((t: any) => {
        const priority = t.priority === 'CRITICAL' || t.priority === 'HIGH' ? '紧急' : t.priority === 'MEDIUM' ? '建议' : '计划'
        return {
          date: t.earliestStartTime ? new Date(t.earliestStartTime).toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' }) : '待定',
          day: t.earliestStartTime ? new Date(t.earliestStartTime).toLocaleDateString('zh-CN', { weekday: 'short' }) : '',
          device: t.equipmentName || '未知设备',
          action: t.name || t.description || '常规维保',
          hours: t.estimatedDurationMinutes ? `${Math.round(t.estimatedDurationMinutes / 60)}h` : '-',
          priority,
          color: priority === '紧急' ? '#ff4d4f' : priority === '建议' ? '#fa8c16' : '#8c8c8c',
        }
      })
      setRecommendations(recList)

      // 技术人员列表
      const techs = (techRes.status === 'fulfilled' ? techRes.value : []) as any[]
      setTechnicianList(Array.isArray(techs) ? techs : [])
    } catch (e) {
      console.error('PredictiveMaintenance load error:', e)
    } finally {
      setLoading(false)
    }
  }

  /* 加载选中设备的趋势数据：健康评分历史 + AI预测 */
  const loadTrendData = async (equipmentId: string) => {
    try {
      const [healthTrendRes, predHistoryRes] = await Promise.allSettled([
        sensorDataApi.getHealthTrend(equipmentId, 30),
        predictionApi.getHistory(equipmentId, 7),
      ])

      const td: { date: string; value: number; type: string }[] = []

      // 健康评分历史趋势
      const healthTrend = healthTrendRes.status === 'fulfilled' ? healthTrendRes.value : null
      if (Array.isArray(healthTrend)) {
        healthTrend.forEach((p: any) => {
          const date = p.date || p.timestamp || ''
          if (date) td.push({ date, value: p.score ?? p.healthScore ?? p.value ?? 0, type: '健康评分' })
        })
      }

      // AI预测趋势
      const predHistory = predHistoryRes.status === 'fulfilled' ? predHistoryRes.value : null
      if (Array.isArray(predHistory)) {
        predHistory.forEach((p: any) => {
          const date = p.createdAt ? p.createdAt.substring(0, 10) : ''
          if (date && p.faultProbability != null) {
            td.push({ date, value: Math.round((1 - p.faultProbability) * 100), type: 'AI预测健康' })
          }
        })
      }

      setTrendData(td)
    } catch {
      setTrendData([])
    }
  }

  /* AI全量诊断 */
  const handleFullDiagnosis = async () => {
    if (devices.length === 0) return
    setDiagnosing(true)
    try {
      const ids = devices.map(d => d.id)
      await predictionApi.predictBatch(ids)
      message.success('AI全量诊断已触发，请稍后刷新查看结果')
      // 重新加载数据以获取最新预测结果
      setTimeout(() => loadAllData(), 2000)
    } catch {
      message.error('AI诊断触发失败，请重试')
    } finally {
      setDiagnosing(false)
    }
  }

  /* 过滤和排序设备 */
  const filteredDevices = devices
    .filter(d => !zoneFilter || zoneFilter === 'all' || d.zone.includes(zoneFilter))
    .sort((a, b) => {
      if (sortMode === 'risk') {
        const riskOrder = { high: 0, medium: 1, healthy: 2 }
        return riskOrder[a.riskLevel] - riskOrder[b.riskLevel] || a.healthScore - b.healthScore
      }
      if (sortMode === 'score') return a.healthScore - b.healthScore
      return a.code.localeCompare(b.code)
    })

  /* ── 趋势图配置 ── */
  const lineConfig = {
    data: trendData,
    xField: 'date',
    yField: 'value',
    colorField: 'type',
    smooth: true,
    height: 240,
    yAxis: { title: { text: '健康评分' }, min: 0, max: 100 },
    color: ['#1677ff', '#ff4d4f', '#faad14'],
    lineStyle: (d: any) => {
      if (d.type === 'AI预测健康') return { lineDash: [4, 4], lineWidth: 2 }
      return { lineWidth: 2.5 }
    },
    point: { sizeField: (d: any) => d.type === '健康评分' ? 3 : 0 },
    interaction: { tooltip: { marker: false } },
  }

  /* 派单：先创建故障案例，再一键派工 */
  const handleDispatch = async () => {
    if (!selectedDevice) return
    setDispatchLoading(true)
    try {
      const tech = selectedTechnicianId
        ? technicianList.find((t: any) => t.id === selectedTechnicianId)
        : technicianList[0]

      // 1. 创建故障案例
      const faultCase = await faultCaseApi.create({
        equipmentId: selectedDevice.id,
        title: `${selectedDevice.name} - 紧急维修`,
        description: selectedDevice.aiDetail || `健康评分 ${selectedDevice.healthScore}，需紧急维修`,
        riskLevel: selectedDevice.riskLevel === 'high' ? 'HIGH' : selectedDevice.riskLevel === 'medium' ? 'MEDIUM' : 'LOW',
      }) as any

      // 2. 一键派工
      await dispatchFromFaultCase({
        faultCaseId: faultCase?.id || faultCase,
        technicianId: tech?.id,
      })
      message.success(`已派单给${tech?.name || '可用技师'}，工单已创建`)
      setDispatchModalOpen(false)
      setSelectedTechnicianId(undefined)
    } catch (e: any) {
      console.error('Dispatch error:', e)
      message.error(e?.message || '派单失败，请重试')
    } finally {
      setDispatchLoading(false)
    }
  }

  return (
    <div className={styles.container}>
      {/* 页头 */}
      <div className={styles.pageHeader}>
        <div>
          <div className={styles.pageTitle}>AI预测性维护</div>
          <div className={styles.pageSub}>基于时序数据建模，提前预警隐性故障 · 从被动抢修升级为主动预防</div>
        </div>
        <div className={styles.pageActions}>
          <Button icon={<ReloadOutlined />} onClick={loadAllData} loading={loading}>刷新分析</Button>
          <Button type="primary" icon={<RobotOutlined />} loading={diagnosing} onClick={handleFullDiagnosis}>AI全量诊断</Button>
        </div>
      </div>

      {loading ? (
        <div style={{ display: 'flex', justifyContent: 'center', padding: 100 }}><Spin size="large" /></div>
      ) : (
      <>
      {/* AI状态Banner */}
      <div className={styles.aiBanner}>
        <RobotOutlined style={{ marginRight: 8 }} />
        已接入 <strong>{devices.length}</strong> 台设备 | 高风险 <strong style={{ color: '#ff4d4f' }}>{kpis[0]?.value ?? 0}</strong> 台 | 中风险 <strong style={{ color: '#fa8c16' }}>{kpis[1]?.value ?? 0}</strong> 台 | 预测准确率 <strong style={{ color: '#1677ff' }}>{kpis[3]?.value ?? 0}%</strong>
      </div>

      {/* 模型就绪状态（冷启动提示） */}
      {modelReadiness && (
        <div className={styles.aiBanner} style={{
          background: modelReadiness.statusColor === 'green'
            ? 'linear-gradient(135deg, #f6ffed 0%, #d9f7be 100%)'
            : modelReadiness.statusColor === 'orange'
            ? 'linear-gradient(135deg, #fff7e6 0%, #ffe7ba 100%)'
            : 'linear-gradient(135deg, #fff1f0 0%, #ffccc7 100%)',
          color: '#333',
        }}>
          <span style={{ marginRight: 6 }}>
            {modelReadiness.statusColor === 'green' ? <CheckCircleOutlined style={{ color: '#52c41a' }} />
              : modelReadiness.statusColor === 'orange' ? <ExclamationCircleOutlined style={{ color: '#fa8c16' }} />
              : <WarningOutlined style={{ color: '#ff4d4f' }} />}
          </span>
          <strong>{modelReadiness.statusLabel}</strong>
          {!modelReadiness.ready && (
            <>
              <span style={{ margin: '0 8px', color: '#8c8c8c' }}>|</span>
              <span>训练样本 {modelReadiness.sampleCount}/{modelReadiness.minRequiredSamples}</span>
              <Progress
                percent={modelReadiness.sampleProgress}
                size="small"
                style={{ width: 80, marginLeft: 8, display: 'inline-block', verticalAlign: 'middle' }}
                strokeColor={modelReadiness.sampleProgress >= 100 ? '#52c41a' : '#fa8c16'}
              />
            </>
          )}
        </div>
      )}

      {/* KPI */}
      <div className={styles.kpiRow}>
        {kpis.map((k, i) => (
          <div key={i} className={styles.kpiCard} style={{ borderLeft: `3px solid ${k.color}` }}>
            <div className={styles.kpiLabel}>{k.icon} {k.label}</div>
            <div className={styles.kpiValue} style={{ color: k.color }}>{k.value}<span className={styles.kpiUnit}>{k.unit}</span></div>
          </div>
        ))}
      </div>

      {/* 两列布局：设备排名 + 趋势/推荐 */}
      <div className={styles.mainRow}>
        {/* 左列：设备健康排名 */}
        <Card className={styles.leftCard} title="设备健康排名" extra={
          <div style={{ display: 'flex', gap: 8 }}>
            <Select size="small" style={{ width: 120 }} value={zoneFilter} onChange={setZoneFilter} placeholder="区域" options={zoneOptions} />
            <Select size="small" style={{ width: 100 }} value={sortMode} onChange={setSortMode} options={[
              { value: 'risk', label: '风险排序' }, { value: 'score', label: '评分升序' }, { value: 'id', label: '设备编号' },
            ]} />
          </div>
        }>
          <div className={styles.tagLegend}>
            <Tag color="red">危险 (&lt;60)</Tag>
            <Tag color="orange">注意 (60-80)</Tag>
            <Tag color="green">健康 (≥80)</Tag>
          </div>
          <div className={styles.deviceList}>
            {filteredDevices.length === 0 ? (
              <Empty description="暂无设备数据" image={Empty.PRESENTED_IMAGE_SIMPLE} />
            ) : filteredDevices.map(device => (
              <div
                key={device.id}
                className={`${styles.deviceCard} ${selectedDevice?.id === device.id ? styles.deviceCardSelected : ''} ${styles[`device_${device.riskLevel}`]}`}
                onClick={() => setSelectedDevice(device)}
              >
                <div className={styles.deviceHeader}>
                  <div className={styles.deviceName}>{device.name}</div>
                  <Tag color={device.riskColor} style={{ margin: 0 }}>{device.riskTag}</Tag>
                </div>
                <div className={styles.deviceMeta}>{device.code} · {device.zone}</div>
                <div className={styles.deviceHealthRow}>
                  <Progress percent={device.healthScore} showInfo={false} size="small" strokeColor={healthColor(device.healthScore)} style={{ width: 100 }} />
                  <span style={{ fontSize: 14, fontWeight: 700, color: healthColor(device.healthScore) }}>{device.healthScore}</span>
                </div>
                {device.aiDiagnosis && (
                  <div className={styles.deviceAi}>
                    <RobotOutlined /> {device.aiDiagnosis}
                  </div>
                )}
                {device.riskLevel === 'high' && (
                  <div className={styles.deviceActions}>
                    <Button size="small" type="primary" danger icon={<ToolOutlined />} onClick={(e) => { e.stopPropagation(); setDispatchModalOpen(true) }}>立即派单</Button>
                    <Button size="small" icon={<LineChartOutlined />}>趋势详情</Button>
                  </div>
                )}
                {device.riskLevel === 'medium' && (
                  <div className={styles.deviceActions}>
                    <Button size="small" type="primary" ghost onClick={() => navigate('/work-order')}>排程维保</Button>
                    <Button size="small" icon={<LineChartOutlined />}>趋势详情</Button>
                  </div>
                )}
              </div>
            ))}
          </div>
        </Card>

        {/* 右列：趋势 + 推荐 */}
        <div className={styles.rightCol}>
          {/* 趋势预测图 */}
          <Card className={styles.trendCard} title={
            <span>{selectedDevice?.name ?? '选择设备'} · 健康趋势 <Tag color="blue" style={{ marginLeft: 8 }}>AI预测</Tag></span>
          }>
            {trendData.length > 0 ? (
              <Line {...lineConfig} />
            ) : (
              <Empty description="暂无趋势数据" image={Empty.PRESENTED_IMAGE_SIMPLE} style={{ padding: 40 }} />
            )}
            {selectedDevice?.riskLevel !== 'healthy' && selectedDevice?.aiDetail && (
              <div className={styles.predictionBox}>
                <div style={{ fontWeight: 500, marginBottom: 4 }}><WarningOutlined /> AI预测结果</div>
                <div style={{ fontSize: 13, color: '#595959' }}>{selectedDevice.aiDetail}</div>
              </div>
            )}
          </Card>

          {/* AI维保推荐 */}
          <Card className={styles.recommendCard} title="AI推荐维保计划" extra={
            <Button type="primary" size="small" icon={<ThunderboltOutlined />} onClick={() => navigate('/work-order')}>一键生成维保工单</Button>
          }>
            {recommendations.length === 0 ? (
              <Empty description="暂无维保推荐" image={Empty.PRESENTED_IMAGE_SIMPLE} />
            ) : (
            <Timeline items={recommendations.map((rec, i) => ({
              color: rec.color,
              children: (
                <div key={i} className={styles.recItem}>
                  <div className={styles.recDate}>{rec.date} {rec.day && <span style={{ color: '#8c8c8c', fontSize: 12 }}>({rec.day})</span>}</div>
                  <div className={styles.recContent}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                      <strong>{rec.device}</strong>
                      <Tag color={rec.priority === '紧急' ? 'red' : rec.priority === '建议' ? 'orange' : 'default'} style={{ fontSize: 11 }}>{rec.priority}</Tag>
                    </div>
                    <div style={{ fontSize: 12, color: '#595959', marginTop: 2 }}>{rec.action} · 预计工时 {rec.hours}</div>
                  </div>
                </div>
              ),
            }))} />
            )}
          </Card>
        </div>
      </div>
      </>)}

      {/* 派单弹窗 */}
      <Modal
        title="紧急维修派单"
        open={dispatchModalOpen}
        onCancel={() => setDispatchModalOpen(false)}
        onOk={handleDispatch}
        okText="立即派单"
        confirmLoading={dispatchLoading}
        width={480}
      >
        <div style={{ marginBottom: 16 }}>
          <div style={{ fontSize: 13, color: '#595959', marginBottom: 4 }}>派单设备</div>
          <div style={{ fontWeight: 500 }}>{selectedDevice?.name} {selectedDevice?.code}</div>
        </div>
        <div style={{ marginBottom: 16 }}>
          <div style={{ fontSize: 13, color: '#595959', marginBottom: 4 }}>故障描述</div>
          <div style={{ background: '#fafafa', padding: 10, borderRadius: 6, fontSize: 13 }}>{selectedDevice?.aiDetail || '暂无描述'}</div>
        </div>
        <div style={{ marginBottom: 16 }}>
          <div style={{ fontSize: 13, color: '#595959', marginBottom: 4 }}>可用技术人员</div>
          {technicianList.length === 0 ? (
            <Empty description="暂无可用技术人员" image={Empty.PRESENTED_IMAGE_SIMPLE} />
          ) : (
            <>
              <Select
                style={{ width: '100%' }}
                placeholder="请选择技术人员"
                value={selectedTechnicianId}
                onChange={setSelectedTechnicianId}
                options={technicianList.map((t: any) => ({
                  value: t.id,
                  label: `${t.name}（${t.team || '未分配'} · ${t.status === 'AVAILABLE' ? '空闲' : t.status === 'BUSY' ? '忙碌' : '离线'}）`,
                }))}
              />
              {(selectedTechnicianId ? technicianList.find((t: any) => t.id === selectedTechnicianId) : technicianList[0]) && (
                <div style={{ display: 'flex', alignItems: 'center', gap: 10, padding: 10, background: '#f0f5ff', borderRadius: 8, marginTop: 8 }}>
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
        </div>
      </Modal>
    </div>
  )
}

export default PredictiveMaintenance
