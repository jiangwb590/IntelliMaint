import React, { useState, useEffect } from 'react'
import { Tag, Progress, Spin } from 'antd'
import {
  CheckCircleOutlined,
  WarningOutlined,
  CloseCircleOutlined,
  PoweroffOutlined,
} from '@ant-design/icons'
import { Line, Pie } from '@ant-design/charts'
import { useNavigate } from 'react-router-dom'
import styles from './BigScreen.module.css'
import { performanceApi } from '@/services/performanceApi'
import { faultCaseApi } from '@/services/faultCaseApi'
import { equipmentApi } from '@/services/equipmentApi'
import { factoryMapApi } from '@/services/factoryMapApi'

/* ────────── 状态映射 ────────── */

const statusIconMap: Record<string, React.ReactNode> = {
  running: <CheckCircleOutlined style={{ color: '#52c41a' }} />,
  warning: <WarningOutlined style={{ color: '#faad14' }} />,
  fault: <CloseCircleOutlined style={{ color: '#ff4d4f' }} />,
  standby: <PoweroffOutlined style={{ color: '#8c8c8c' }} />,
  normal: <CheckCircleOutlined style={{ color: '#52c41a' }} />,
}
const statusColorMap: Record<string, string> = { running: '#52c41a', warning: '#faad14', fault: '#ff4d4f', standby: '#8c8c8c', normal: '#52c41a' }

/* ────────── 组件 ────────── */

const BigScreen: React.FC = () => {
  const navigate = useNavigate()
  const [now, setNow] = useState(new Date())
  const [loading, setLoading] = useState(true)

  const [kpis, setKpis] = useState<{ label: string; value: string; unit: string; trend: string; trendUp: boolean; color: string }[]>([])
  const [deviceStatus, setDeviceStatus] = useState<{ name: string; status: string; statusText: string; oee: number }[]>([])
  const [alerts, setAlerts] = useState<{ level: string; device: string; detail: string; time: string }[]>([])
  const [technicians, setTechnicians] = useState<{ name: string; score: number; rank: string }[]>([])
  const [workshops, setWorkshops] = useState<{ zone: string; oee: number; devices: number; color: string }[]>([])
  const [trendData, setTrendData] = useState<{ date: string; value: number; type: string }[]>([])
  const [pieData, setPieData] = useState<{ type: string; value: number }[]>([])
  const [workOrderStats, setWorkOrderStats] = useState<{ pending: number; processing: number; review: number; done: number }>({ pending: 0, processing: 0, review: 0, done: 0 })
  const [totalDevices, setTotalDevices] = useState(0)
  const [aiStats, setAiStats] = useState({ diagnosisCount: 0, accuracy: 0, predictedFaults: 0 })

  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 1000)
    return () => clearInterval(timer)
  }, [])

  useEffect(() => {
    loadAllData()
  }, [])

  const loadAllData = async () => {
    setLoading(true)
    try {
      const [statsRes, healthRes, faultRes, overviewRes] = await Promise.allSettled([
        performanceApi.getStats('week'),
        performanceApi.getEquipmentHealth(),
        faultCaseApi.list({}),
        factoryMapApi.getOverview(),
      ])

      // KPI指标
      const stats = (statsRes.status === 'fulfilled' ? statsRes.value : null) as any
      const kpiList = [
        { label: '设备综合效率 OEE', value: stats?.oee ? `${stats.oee}%` : '0%', unit: '', trend: stats?.oeeTrend ? `${stats.oeeTrend > 0 ? '+' : ''}${stats.oeeTrend}%` : '-', trendUp: (stats?.oeeTrend ?? 0) >= 0, color: '#1677ff' },
        { label: '设备在线率', value: stats?.onlineRate ? `${stats.onlineRate}%` : '0%', unit: '', trend: stats?.onlineRateTrend ? `${stats.onlineRateTrend > 0 ? '+' : ''}${stats.onlineRateTrend}%` : '-', trendUp: (stats?.onlineRateTrend ?? 0) >= 0, color: '#52c41a' },
        { label: '平均修复时间 MTTR', value: `${stats?.mttr ?? 0}`, unit: 'h', trend: stats?.mttrTrend ? `${stats.mttrTrend > 0 ? '+' : ''}${stats.mttrTrend}h` : '-', trendUp: (stats?.mttrTrend ?? 0) <= 0, color: '#fa8c16' },
        { label: '平均无故障时间 MTBF', value: `${stats?.mtbf ?? 0}`, unit: 'h', trend: stats?.mtbfTrend ? `${stats.mtbfTrend > 0 ? '+' : ''}${stats.mtbfTrend}h` : '-', trendUp: (stats?.mtbfTrend ?? 0) >= 0, color: '#13c2c2' },
        { label: '本月非计划停机', value: `${stats?.unplannedDowntime ?? 0}`, unit: '次', trend: '-', trendUp: true, color: '#ff4d4f' },
        { label: '故障预警准确率', value: stats?.predictionAccuracy ? `${stats.predictionAccuracy}%` : '0%', unit: '', trend: '-', trendUp: true, color: '#722ed1' },
      ]
      setKpis(kpiList)

      // 设备状态
      const health = (healthRes.status === 'fulfilled' ? healthRes.value : null) as any
      const total = health?.total ?? 0
      setTotalDevices(total)
      const deviceList: { name: string; status: string; statusText: string; oee: number }[] = []
      if (health?.byStatus && typeof health.byStatus === 'object') {
        const statusNames: Record<string, string> = { normal: '运行中', warning: '预警', fault: '故障', offline: '待机' }
        Object.entries(health.byStatus).forEach(([status, count]: [string, any]) => {
          for (let i = 0; i < Math.min(count, 3); i++) {
            deviceList.push({ name: `${statusNames[status] || status}设备 ${i + 1}`, status, statusText: statusNames[status] || status, oee: 0 })
          }
        })
      }
      setDeviceStatus(deviceList)

      // 告警
      const faults = (faultRes.status === 'fulfilled' ? faultRes.value : []) as any[]
      const alertList = Array.isArray(faults) ? faults.slice(0, 5).map((f: any) => ({
        level: f.riskLevel === 'HIGH' || f.riskLevel === 'CRITICAL' ? 'high' : f.riskLevel === 'MEDIUM' ? 'medium' : 'low',
        device: f.equipmentName || f.title || '',
        detail: f.description || f.diagnosisExplanation || '',
        time: f.createdAt ? new Date(f.createdAt).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }) : '',
      })) : []
      setAlerts(alertList)

      // 工单统计
      const pending = Array.isArray(faults) ? faults.filter((f: any) => f.status === 'PENDING_DIAGNOSIS').length : 0
      const processing = Array.isArray(faults) ? faults.filter((f: any) => f.status === 'IN_PROGRESS').length : 0
      const review = Array.isArray(faults) ? faults.filter((f: any) => f.status === 'TO_VERIFY').length : 0
      const done = Array.isArray(faults) ? faults.filter((f: any) => f.status === 'CLOSED').length : 0
      setWorkOrderStats({ pending, processing, review, done })

      // 车间
      const overview = (overviewRes.status === 'fulfilled' ? overviewRes.value : null) as any
      const workshopList = (overview?.workshops || []).slice(0, 4).map((w: any, i: number) => ({
        zone: w.name || `车间${i + 1}`,
        oee: w.oee ?? 0,
        devices: w.equipmentCount ?? 0,
        color: ['#1677ff', '#faad14', '#52c41a', '#13c2c2'][i % 4],
      }))
      setWorkshops(workshopList)

      // 趋势数据
      if (stats?.oeeTrend && Array.isArray(stats.oeeTrend)) {
        const td: { date: string; value: number; type: string }[] = []
        stats.oeeTrend.forEach((p: any) => {
          td.push({ date: p.date || p.label || '', value: p.oee ?? p.value ?? 0, type: 'OEE(%)' })
          td.push({ date: p.date || p.label || '', value: p.mttr ?? 0, type: 'MTTR(h)' })
        })
        setTrendData(td)
      }

      // 故障分布
      if (stats?.faultDistribution && Array.isArray(stats.faultDistribution)) {
        setPieData(stats.faultDistribution.map((f: any) => ({ type: f.name || f.type, value: f.value || f.count || 0 })))
      }

      // AI统计
      setAiStats({
        diagnosisCount: stats?.aiDiagnosisCount ?? 0,
        accuracy: stats?.predictionAccuracy ?? 0,
        predictedFaults: stats?.predictedFaults ?? 0,
      })

      // 维修人员排名
      if (stats?.technicianRanking && Array.isArray(stats.technicianRanking)) {
        setTechnicians(stats.technicianRanking.slice(0, 5).map((t: any, i: number) => ({
          name: t.name || `技师${i + 1}`,
          score: t.score ?? 0,
          rank: i === 0 ? '🥇' : i === 1 ? '🥈' : i === 2 ? '🥉' : '',
        })))
      }
    } catch (e) {
      console.error('BigScreen load error:', e)
    } finally {
      setLoading(false)
    }
  }

  const lineConfig = {
    data: trendData,
    xField: 'date',
    yField: 'value',
    colorField: 'type',
    height: 220,
    smooth: true,
    color: ['#1677ff', '#ff7875'],
    point: { sizeField: 2 },
    interaction: { tooltip: { marker: false } },
  }

  const pieConfig = {
    data: pieData,
    angleField: 'value',
    colorField: 'type',
    height: 180,
    innerRadius: 0.55,
    color: ['#ff7875', '#ffc53d', '#4096ff', '#95de64', '#d9d9d9'],
    label: false as const,
    interaction: { tooltip: { marker: false } },
  }

  return (
    <div className={styles.screen}>
      {/* 头部 */}
      <header className={styles.header}>
        <div className={styles.headerLeft}>
          <div className={styles.headerTitle}>智能设备管理系统</div>
          <div className={styles.headerSub}>AI大模型赋能 · 全生命周期设备管理平台</div>
        </div>
        <div className={styles.headerCenter}>
          <div className={styles.clock}>{now.toLocaleTimeString('zh-CN')}</div>
          <div className={styles.date}>{now.toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric' })}</div>
        </div>
        <div className={styles.headerRight}>
          <span className={styles.systemStatus}><CheckCircleOutlined /> 系统运行正常</span>
          <span className={styles.deviceCount}>接入设备：{totalDevices}台</span>
          <button className={styles.closeBtn} onClick={() => navigate('/home')}>退出大屏</button>
        </div>
      </header>

      {loading ? <div style={{ display: 'flex', justifyContent: 'center', padding: 100 }}><Spin size="large" /></div> : (
      <>
      {/* KPI条 */}
      <div className={styles.kpiStrip}>
        {kpis.map((k, i) => (
          <div key={i} className={styles.kpiItem}>
            <div className={styles.kpiLabel}>{k.label}</div>
            <div className={styles.kpiValue} style={{ color: k.color }}>{k.value}<span className={styles.kpiUnit}>{k.unit}</span></div>
            <div className={styles.kpiTrend} style={{ color: k.trendUp ? '#52c41a' : '#ff4d4f' }}>↑ {k.trend}</div>
          </div>
        ))}
      </div>

      {/* 三列主体 */}
      <div className={styles.main}>
        {/* 左列 */}
        <div className={styles.leftCol}>
          <div className={styles.panel}>
            <div className={styles.panelTitle}>关键设备实时状态</div>
            <div className={styles.deviceList}>
              {deviceStatus.length === 0 ? <div style={{ textAlign: 'center', padding: 20, color: '#8c8c8c' }}>暂无设备数据</div> : 
              deviceStatus.map((d, i) => (
                <div key={i} className={styles.deviceRow}>
                  <span className={styles.deviceName}>{d.name}</span>
                  <span className={styles.deviceStatus} style={{ color: statusColorMap[d.status] }}>{statusIconMap[d.status]} {d.statusText}</span>
                  <span className={styles.deviceOee}>{d.oee > 0 ? `${d.oee}%` : '-'}</span>
                </div>
              ))}
            </div>
          </div>

          <div className={styles.panel}>
            <div className={styles.panelTitle}>今日工单概况</div>
            <div className={styles.orderStats}>
              <div className={styles.orderStat}><span className={styles.orderVal} style={{ color: '#ff4d4f' }}>{workOrderStats.pending}</span><span className={styles.orderLabel}>待派单</span></div>
              <div className={styles.orderStat}><span className={styles.orderVal} style={{ color: '#faad14' }}>{workOrderStats.processing}</span><span className={styles.orderLabel}>处理中</span></div>
              <div className={styles.orderStat}><span className={styles.orderVal} style={{ color: '#1677ff' }}>{workOrderStats.review}</span><span className={styles.orderLabel}>待验收</span></div>
              <div className={styles.orderStat}><span className={styles.orderVal} style={{ color: '#52c41a' }}>{workOrderStats.done}</span><span className={styles.orderLabel}>已完成</span></div>
            </div>
          </div>
        </div>

        {/* 中列 */}
        <div className={styles.centerCol}>
          <div className={styles.panel}>
            <div className={styles.panelTitle}>近30日 OEE/MTTR趋势</div>
            {trendData.length > 0 ? <Line {...lineConfig} /> : <div style={{ textAlign: 'center', padding: 40, color: '#8c8c8c' }}>暂无趋势数据</div>}
          </div>

          <div className={styles.panel}>
            <div className={styles.panelTitle}>车间设备分布与效率</div>
            <div className={styles.workshopGrid}>
              {workshops.length === 0 ? <div style={{ textAlign: 'center', padding: 20, color: '#8c8c8c' }}>暂无车间数据</div> :
              workshops.map((w, i) => (
                <div key={i} className={styles.workshopCard} style={{ borderLeft: `3px solid ${w.color}` }}>
                  <div className={styles.wsName}>{w.zone}</div>
                  <div className={styles.wsOee} style={{ color: w.color }}>{w.oee}%</div>
                  <Progress percent={w.oee} showInfo={false} strokeColor={w.color} size="small" />
                  <div className={styles.wsDevices}>{w.devices}台设备</div>
                </div>
              ))}
            </div>
          </div>

          <div className={styles.panel}>
            <div className={styles.panelTitle}>本月故障类型分布</div>
            {pieData.length > 0 ? (
            <div style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
              <div style={{ flex: 1 }}><Pie {...pieConfig} /></div>
              <div className={styles.pieLegend}>
                {pieData.map((d, i) => (
                  <div key={i} className={styles.legendItem}>
                    <span className={styles.legendDot} style={{ background: ['#ff7875', '#ffc53d', '#4096ff', '#95de64', '#d9d9d9'][i % 5] }} />
                    <span>{d.type}</span>
                    <strong style={{ color: '#fff' }}>{d.value}%</strong>
                  </div>
                ))}
              </div>
            </div>
            ) : <div style={{ textAlign: 'center', padding: 20, color: '#8c8c8c' }}>暂无故障分布数据</div>}
          </div>
        </div>

        {/* 右列 */}
        <div className={styles.rightCol}>
          <div className={styles.panel}>
            <div className={styles.panelTitle}>实时故障预警</div>
            <div className={styles.alertList}>
              {alerts.length === 0 ? <div style={{ textAlign: 'center', padding: 20, color: '#8c8c8c' }}>暂无告警</div> :
              alerts.map((a, i) => (
                <div key={i} className={styles.alertRow}>
                  <span className={styles.alertLevel} style={{ color: a.level === 'high' ? '#ff4d4f' : a.level === 'medium' ? '#faad14' : '#1677ff' }}>
                    {a.level === 'high' ? '●' : a.level === 'medium' ? '●' : '○'}
                  </span>
                  <div className={styles.alertContent}>
                    <div className={styles.alertDevice}>{a.device}</div>
                    <div className={styles.alertDetail}>{a.detail}</div>
                  </div>
                  <span className={styles.alertTime}>{a.time}</span>
                </div>
              ))}
            </div>
          </div>

          <div className={styles.panel}>
            <div className={styles.panelTitle}>本月维修绩效排名</div>
            <div className={styles.rankList}>
              {technicians.length === 0 ? <div style={{ textAlign: 'center', padding: 20, color: '#8c8c8c' }}>暂无排名数据</div> :
              technicians.map((t, i) => (
                <div key={i} className={styles.rankRow}>
                  <span className={styles.rankBadge}>{t.rank || `${i + 1}`}</span>
                  <span className={styles.rankName}>{t.name}</span>
                  <Progress percent={t.score} showInfo={false} strokeColor={i === 0 ? '#52c41a' : i === 1 ? '#1677ff' : '#faad14'} size="small" style={{ width: 80 }} />
                  <span className={styles.rankScore}>{t.score}分</span>
                </div>
              ))}
            </div>
          </div>

          <div className={styles.panel}>
            <div className={styles.panelTitle}>AI智能诊断统计</div>
            <div className={styles.aiStats}>
              <div className={styles.aiStat}><span className={styles.aiVal}>{aiStats.diagnosisCount.toLocaleString()}</span><span className={styles.aiLabel}>本月诊断次数</span></div>
              <div className={styles.aiStat}><span className={styles.aiVal} style={{ color: '#52c41a' }}>{aiStats.accuracy}%</span><span className={styles.aiLabel}>一次准确率</span></div>
              <div className={styles.aiStat}><span className={styles.aiVal} style={{ color: '#1677ff' }}>{aiStats.predictedFaults}</span><span className={styles.aiLabel}>预警拦截故障</span></div>
              <div className={styles.aiStat}><span className={styles.aiVal} style={{ color: '#722ed1' }}>-</span><span className={styles.aiLabel}>知识库文档</span></div>
            </div>
          </div>
        </div>
      </div>
      </>)}
    </div>
  )
}

export default BigScreen
