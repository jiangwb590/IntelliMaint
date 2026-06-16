import React, { useState, useEffect } from 'react'
import { Card, Tag, Button, Alert, Spin, Progress } from 'antd'
import {
  AlertOutlined,
  ToolOutlined,
  CheckCircleOutlined,
  RightOutlined,
  BellOutlined,
  FullscreenOutlined,
  DownloadOutlined,
  ClockCircleOutlined,
} from '@ant-design/icons'
import { Line, Pie, Bar } from '@ant-design/charts'
import { useNavigate } from 'react-router-dom'
import { useAuthStore } from '@/store/authStore'
import styles from './Home.module.css'
import { performanceApi } from '@/services/performanceApi'
import { faultCaseApi } from '@/services/faultCaseApi'
import { factoryMapApi } from '@/services/factoryMapApi'

/* ────────── 类型 ────────── */

interface AlertItem {
  id: string
  level: 'high' | 'medium' | 'low'
  equipment: string
  detail: string
  tag: string
}

interface WorkOrderItem {
  id: string
  code: string
  title: string
  status: string
  tagColor: string
  tagText: string
}

interface PlanItem {
  id: string
  title: string
  time: string
  assignee: string
  status: 'completed' | 'in_progress' | 'pending'
  statusText: string
}

/* ────────── 辅助 ────────── */

const getGreeting = () => {
  const h = new Date().getHours()
  if (h < 6) return '凌晨好'
  if (h < 12) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
}

const getShift = () => {
  const h = new Date().getHours()
  if (h >= 8 && h < 20) return '白班（08:00-20:00）'
  return '夜班（20:00-08:00）'
}

const formatDate = () => {
  const d = new Date()
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日`
}

/* ────────── 组件 ────────── */

const Home: React.FC = () => {
  const navigate = useNavigate()
  const user = useAuthStore(s => s.user)
  const [loading, setLoading] = useState(true)

  // KPI 数据
  const [kpi, setKpi] = useState({
    oee: 0, oeeTrend: '',
    mtbf: 0, mtbfTrend: '',
    mttr: 0, mttrTrend: '',
    downtime: 0, downtimeTrend: '',
  })

  // 健康分布
  const [healthData, setHealthData] = useState<{ type: string; value: number }[]>([])
  const [healthMeta, setHealthMeta] = useState({ total: 0, online: 0, offline: 0 })

  // OEE 趋势
  const [oeeTrendData, setOeeTrendData] = useState<{ date: string; value: number; type: string }[]>([])

  // 车间对比
  const [shopData, setShopData] = useState<{ zone: string; value: number; type: string }[]>([])

  // 预警列表
  const [alerts, setAlerts] = useState<AlertItem[]>([])

  // 工单
  const [orderStats, setOrderStats] = useState({ pending: 0, processing: 0, review: 0, done: 0 })
  const [recentOrders, setRecentOrders] = useState<WorkOrderItem[]>([])

  // 维保计划
  const [plans, setPlans] = useState<PlanItem[]>([])

  useEffect(() => {
    const fetchAll = async () => {
      setLoading(true)
      try {
        const [statsRes, casesRes, overviewRes] = await Promise.all([
          performanceApi.getStats('week').catch(() => null),
          faultCaseApi.list().catch(() => null),
          factoryMapApi.getOverview().catch(() => null),
        ])

        // KPI 数据（后端 PerformanceStatsDTO 现在包含 oee/downtime/oeeTrendData/shopData）
        if (statsRes && typeof statsRes === 'object') {
          const s = statsRes as any
          setKpi({
            oee: s.oee ?? 0,
            oeeTrend: s.oeeTrend != null ? `${s.oeeTrend > 0 ? '+' : ''}${s.oeeTrend}%` : '',
            mtbf: s.mtbf ?? 0,
            mtbfTrend: s.mtbfTrend != null ? `${s.mtbfTrend > 0 ? '+' : ''}${s.mtbfTrend}%` : '',
            mttr: s.mttr ?? 0,
            mttrTrend: s.mttrTrend != null ? `${s.mttrTrend > 0 ? '+' : ''}${s.mttrTrend}%` : '',
            downtime: s.downtime ?? 0,
            downtimeTrend: s.downtimeTrend != null ? `${s.downtimeTrend > 0 ? '+' : ''}${s.downtimeTrend}%` : '',
          })

          // OEE 趋势数据
          if (s.oeeTrendData && Array.isArray(s.oeeTrendData)) {
            setOeeTrendData(s.oeeTrendData)
          }

          // 车间对比数据
          if (s.shopData && Array.isArray(s.shopData)) {
            setShopData(s.shopData)
          }
        }

        // 健康分布（来自 factoryMapApi.getOverview）
        if (overviewRes && (overviewRes as any).workspaceStats) {
          const ws = (overviewRes as any).workspaceStats
          const healthy = ws.healthyCount ?? 0
          const warning = ws.warningCount ?? 0
          const critical = ws.criticalCount ?? 0
          const assessed = healthy + warning + critical
          const offline = ws.offlineCount ?? Math.max(0, (ws.totalEquipment ?? 0) - assessed)
          setHealthData([
            { type: '健康', value: healthy },
            { type: '注意', value: warning },
            { type: '危险', value: critical },
          ])
          setHealthMeta({ total: ws.totalEquipment ?? 0, online: assessed, offline })

          // 从 overview 数据派生预警（不再单独调用 getEquipmentHealth）
          const alertItems: AlertItem[] = []
          if (critical > 0) {
            alertItems.push({ id: 'danger', level: 'high', equipment: `${critical}台危险设备`, detail: '设备健康评分低于60，需立即维护', tag: '高' })
          }
          if (warning > 0) {
            alertItems.push({ id: 'warning', level: 'medium', equipment: `${warning}台注意设备`, detail: '设备健康评分60-80，建议近期巡检', tag: '中' })
          }
          if (ws.activeAlerts > 0) {
            alertItems.push({ id: 'alerts', level: 'high', equipment: `${ws.activeAlerts}条活跃告警`, detail: '存在未处理的设备告警', tag: '高' })
          }
          setAlerts(alertItems.slice(0, 4))
        }

        // 工单（获取全部状态的故障案例，正确统计各状态数量）
        if (casesRes && Array.isArray(casesRes)) {
          const apiCases = casesRes as any[]
          const pending = apiCases.filter((c: any) => c.status === 'PENDING_DIAGNOSIS').length
          const processing = apiCases.filter((c: any) => c.status === 'IN_PROGRESS').length
          const review = apiCases.filter((c: any) => c.status === 'TO_VERIFY').length
          const done = apiCases.filter((c: any) => c.status === 'CLOSED').length
          setOrderStats({ pending, processing, review, done })
          setRecentOrders(apiCases.slice(0, 3).map((fc: any) => ({
            id: fc.id,
            code: `WO-${fc.id?.slice(0, 4) ?? '0000'}`,
            title: fc.title ?? '未知故障',
            status: fc.status,
            tagColor: fc.riskLevel === 'HIGH' ? 'red' : fc.riskLevel === 'MEDIUM' ? 'orange' : 'blue',
            tagText: fc.status === 'PENDING_DIAGNOSIS' ? '紧急' : fc.status === 'IN_PROGRESS' ? '处理中' : fc.status === 'TO_VERIFY' ? '待验收' : '已闭环',
          })))
        }

        // 维保计划（数据来自 API，后续接入 schedulingApi）
      } catch (error) {
        console.error('获取首页数据失败:', error)
      } finally {
        setLoading(false)
      }
    }
    fetchAll()
  }, [])

  /* ── 图表配置 ── */

  const lineConfig = {
    data: oeeTrendData,
    xField: 'date',
    yField: 'value',
    colorField: 'type',
    smooth: true,
    height: 200,
    yAxis: { min: 75, max: 92 },
    lineStyle: (d: any) => {
      if (d.type === '目标') return { lineDash: [4, 4], lineWidth: 1.5 }
      return { lineWidth: 2.5 }
    },
    color: ['#1677ff', '#faad14'],
    point: { shapeField: 'square', sizeField: 4 },
    interaction: { tooltip: { marker: false } },
    style: { lineWidth: 2 },
  }

  const pieConfig = {
    data: healthData,
    angleField: 'value',
    colorField: 'type',
    color: ['#52c41a', '#faad14', '#ff4d4f'],
    innerRadius: 0.6,
    height: 200,
    label: { text: (d: any) => `${d.type} ${d.value}台`, style: { fontSize: 11 } },
    legend: { color: { size: 12 } },
    interaction: { tooltip: { marker: false } },
  }

  const barConfig = {
    data: shopData,
    xField: 'zone',
    yField: 'value',
    colorField: 'type',
    group: true,
    height: 200,
    yAxis: { min: 60, max: 100 },
    color: ['#1677ff', 'rgba(0,0,0,0.06)'],
    style: { radiusTopLeft: 4, radiusTopRight: 4 },
    interaction: { tooltip: { marker: false } },
  }

  /* ── 渲染 ── */

  if (loading) {
    return <div className={styles.loadingWrap}><Spin size="large" tip="加载首页数据..." /></div>
  }

  const alertCount = alerts.filter(a => a.level === 'high' || a.level === 'medium').length

  return (
    <div className={styles.container}>
      {/* 欢迎区 */}
      <div className={styles.greetingRow}>
        <div>
          <div className={styles.greetingTitle}>{getGreeting()}，{user?.name || user?.username || '用户'}</div>
          <div className={styles.greetingSub}>
            今日 {formatDate()} | 当前班次：{getShift()} | 今日设备在线率 <strong style={{ color: '#52c41a' }}>{healthMeta.total > 0 ? Math.round((healthMeta.online / healthMeta.total) * 1000) / 10 : '--'}%</strong>
          </div>
        </div>
        <div className={styles.greetingActions}>
          <Button type="primary" icon={<FullscreenOutlined />} onClick={() => window.open('/big-screen', '_blank')}>查看大屏</Button>
          <Button icon={<DownloadOutlined />}>导出日报</Button>
        </div>
      </div>

      {/* 预警提示条 */}
      {alertCount > 0 && (
        <Alert
          className={styles.alertBanner}
          type="warning"
          showIcon
          icon={<AlertOutlined />}
          message={
            <span>
              <strong>当前有 {alerts.filter(a => a.level === 'high').length} 台设备故障，{alertCount} 条预警待处理</strong>
              {' '}— {alerts.slice(0, 2).map(a => a.equipment).join('，')}
              <a style={{ marginLeft: 8 }} onClick={() => navigate('/predictive-maintenance')}>查看详情 &rarr;</a>
            </span>
          }
          closable
        />
      )}

      {/* KPI 卡片 */}
      <div className={styles.kpiRow}>
        <div className={`${styles.kpiCard} ${styles.kpiBlue}`}>
          <div className={styles.kpiLabel}>设备综合效率 OEE</div>
          <div className={styles.kpiValue}>{kpi.oee}<span className={styles.kpiUnit}>%</span></div>
          <div className={styles.kpiTrendUp}><RightOutlined style={{ transform: 'rotate(-90deg)', fontSize: 10 }} /> 较上月 {kpi.oeeTrend}</div>
        </div>
        <div className={`${styles.kpiCard} ${styles.kpiGreen}`}>
          <div className={styles.kpiLabel}>平均无故障时间 MTBF</div>
          <div className={styles.kpiValue}>{kpi.mtbf}<span className={styles.kpiUnit}>h</span></div>
          <div className={styles.kpiTrendUp}><RightOutlined style={{ transform: 'rotate(-90deg)', fontSize: 10 }} /> 较上月 {kpi.mtbfTrend}</div>
        </div>
        <div className={`${styles.kpiCard} ${styles.kpiOrange}`}>
          <div className={styles.kpiLabel}>平均修复时间 MTTR</div>
          <div className={styles.kpiValue}>{kpi.mttr}<span className={styles.kpiUnit}>h</span></div>
          <div className={styles.kpiTrendUp}><RightOutlined style={{ transform: 'rotate(90deg)', fontSize: 10 }} /> 较上月 {kpi.mttrTrend} 好转</div>
        </div>
        <div className={`${styles.kpiCard} ${styles.kpiRed}`}>
          <div className={styles.kpiLabel}>本月非计划停机</div>
          <div className={styles.kpiValue}>{kpi.downtime}<span className={styles.kpiUnit}>次</span></div>
          <div className={styles.kpiTrendUp}><RightOutlined style={{ transform: 'rotate(90deg)', fontSize: 10 }} /> 较上月 {kpi.downtimeTrend} 好转</div>
        </div>
      </div>

      {/* 趋势图 + 健康分布 */}
      <div className={styles.row2}>
        <Card className={styles.chartCard} title="近7日 OEE趋势" extra={
          <div style={{ display: 'flex', gap: 6 }}>
            <Button size="small" type="primary" ghost>7日</Button>
            <Button size="small">30日</Button>
            <Button size="small">季度</Button>
          </div>
        }>
          {oeeTrendData.length > 0 && <Line {...lineConfig} />}
        </Card>
        <Card className={styles.chartCard} title="设备健康度分布">
          <div className={styles.healthRow}>
            <div className={styles.healthPieWrap}>
              {healthData.length > 0 && <Pie {...pieConfig} />}
            </div>
            <div className={styles.healthLegend}>
              <div className={styles.healthLegendItem}>
                <span className={styles.dot} style={{ background: '#52c41a' }} />
                <span>健康（≥80分）</span>
                <strong style={{ color: '#52c41a' }}>{healthData.find(d => d.type === '健康')?.value ?? 0}台 · {healthMeta.total > 0 ? Math.round(((healthData.find(d => d.type === '健康')?.value ?? 0) / healthMeta.total) * 100) : 0}%</strong>
              </div>
              <div className={styles.healthLegendItem}>
                <span className={styles.dot} style={{ background: '#faad14' }} />
                <span>注意（60-80分）</span>
                <strong style={{ color: '#faad14' }}>{healthData.find(d => d.type === '注意')?.value ?? 0}台 · {healthMeta.total > 0 ? Math.round(((healthData.find(d => d.type === '注意')?.value ?? 0) / healthMeta.total) * 100) : 0}%</strong>
              </div>
              <div className={styles.healthLegendItem}>
                <span className={styles.dot} style={{ background: '#ff4d4f' }} />
                <span>危险（&lt;60分）</span>
                <strong style={{ color: '#ff4d4f' }}>{healthData.find(d => d.type === '危险')?.value ?? 0}台 · {healthMeta.total > 0 ? Math.round(((healthData.find(d => d.type === '危险')?.value ?? 0) / healthMeta.total) * 100) : 0}%</strong>
              </div>
              <div className={styles.healthDivider} />
              <div className={styles.healthSummary}>
                接入设备总计：<strong>{healthMeta.total}</strong> | 在线：<strong style={{ color: '#52c41a' }}>{healthMeta.online}</strong> | 离线：<strong style={{ color: '#8c8c8c' }}>{healthMeta.offline}</strong>
              </div>
            </div>
          </div>
        </Card>
      </div>

      {/* 预警 + 工单 + 维保计划 */}
      <div className={styles.row3}>
        {/* 故障预警 */}
        <Card className={styles.colCard} title={<span><BellOutlined style={{ color: '#ff4d4f', marginRight: 6 }} />故障预警</span>} extra={<a onClick={() => navigate('/predictive-maintenance')}>全部 &rarr;</a>}>
          <div className={styles.alertList}>
            {alerts.map(item => (
              <div key={item.id} className={`${styles.alertItem} ${styles[`alertItem_${item.level}`]}`}>
                <AlertOutlined className={styles.alertIcon} style={{ color: item.level === 'high' ? '#ff4d4f' : item.level === 'medium' ? '#faad14' : '#1677ff' }} />
                <div className={styles.alertContent}>
                  <div className={styles.alertEquipment}>{item.equipment}</div>
                  <div className={styles.alertDetail}>{item.detail}</div>
                </div>
                <Tag color={item.level === 'high' ? 'red' : item.level === 'medium' ? 'orange' : 'blue'}>{item.tag}</Tag>
              </div>
            ))}
          </div>
        </Card>

        {/* 待处理工单 */}
        <Card className={styles.colCard} title={<span><ToolOutlined style={{ color: '#1677ff', marginRight: 6 }} />待处理工单</span>} extra={<a onClick={() => navigate('/work-order')}>工单看板 &rarr;</a>}>
          <div className={styles.orderStats}>
            <div className={styles.orderStatItem} style={{ background: '#fff2f0' }}>
              <div className={styles.orderStatValue} style={{ color: '#ff4d4f' }}>{orderStats.pending}</div>
              <div className={styles.orderStatLabel}>待派单</div>
            </div>
            <div className={styles.orderStatItem} style={{ background: '#fffbe6' }}>
              <div className={styles.orderStatValue} style={{ color: '#faad14' }}>{orderStats.processing}</div>
              <div className={styles.orderStatLabel}>处理中</div>
            </div>
            <div className={styles.orderStatItem} style={{ background: '#e6f4ff' }}>
              <div className={styles.orderStatValue} style={{ color: '#1677ff' }}>{orderStats.review}</div>
              <div className={styles.orderStatLabel}>待验收</div>
            </div>
            <div className={styles.orderStatItem} style={{ background: '#f6ffed' }}>
              <div className={styles.orderStatValue} style={{ color: '#52c41a' }}>{orderStats.done}</div>
              <div className={styles.orderStatLabel}>今日完成</div>
            </div>
          </div>
          <div className={styles.orderListLabel}>最近工单</div>
          <div className={styles.orderList}>
            {recentOrders.map(item => (
              <div key={item.id} className={styles.orderItem} onClick={() => navigate('/work-order')}>
                <span>{item.code} · {item.title}</span>
                <Tag color={item.tagColor}>{item.tagText}</Tag>
              </div>
            ))}
          </div>
        </Card>

        {/* 今日维保计划 */}
        <Card className={styles.colCard} title={<span><ClockCircleOutlined style={{ color: '#1677ff', marginRight: 6 }} />今日维保计划</span>} extra={<a onClick={() => navigate('/inspection-plan')}>全部 &rarr;</a>}>
          <div className={styles.planList}>
            {plans.map(item => (
              <div key={item.id} className={styles.planItem}>
                <span className={styles.planDot} style={{ background: item.status === 'completed' ? '#52c41a' : item.status === 'in_progress' ? '#1677ff' : '#d9d9d9' }} />
                <div className={styles.planContent}>
                  <div className={styles.planTitle}>{item.title}</div>
                  <div className={styles.planMeta}>{item.time} · {item.statusText} · {item.assignee}</div>
                </div>
                <Tag color={item.status === 'completed' ? 'green' : item.status === 'in_progress' ? 'blue' : 'default'}>{item.statusText}</Tag>
              </div>
            ))}
          </div>
        </Card>
      </div>

      {/* 车间OEE对比 */}
      <Card className={styles.barCard} title="各车间设备效率对比（本月）" extra={<span style={{ fontSize: 13, color: '#8c8c8c' }}>目标OEE：85%</span>}>
        {shopData.length > 0 && <Bar {...barConfig} />}
      </Card>
    </div>
  )
}

export default Home
