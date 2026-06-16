import React, { useState, useEffect, useCallback } from 'react'
import { Card, Tag, Button, Table, Select, Alert, Modal, Spin, Empty, message } from 'antd'
import {
  DownloadOutlined,
  FileExcelOutlined,
  FilePdfOutlined,
  RobotOutlined,
  ArrowUpOutlined,
  ArrowDownOutlined,
} from '@ant-design/icons'
import { Line, Pie, Bar } from '@ant-design/charts'
import { performanceApi } from '@/services/performanceApi'
import api from '@/services/api'
import { reportApi } from '@/services/reportApi'
import styles from './ReportsCenter.module.css'

/* ────────── 类型 ────────── */

interface StatsData {
  oee: number | null
  oeeTrend: number | null
  mtbf: number | null
  mtbfTrend: number | null
  mttr: number | null
  mttrTrend: number | null
  downtime: number | null
  downtimeTrend: number | null
  oeeTrendData: Array<{ date: string; value: number; type: string }>
  shopData: Array<{ zone: string; value: number; type: string }>
  faultTypeDistribution: Array<{ typeName: string; count: number; percentage: number; color: string }>
}

interface EquipmentOeeItem {
  equipmentId: string
  equipmentName: string
  equipmentCode: string
  oeeRate: number
  availabilityRate: number
  performanceRate: number
  qualityRate: number
}

interface OeeOverview {
  avgOee: number
  avgAvailability: number
  avgPerformance: number
  avgQuality: number
  equipmentCount: number
  equipmentList: EquipmentOeeItem[]
}

interface AiInsight {
  type: string
  title: string
  content: string
  action: string
}

/* ────────── 组件 ────────── */

const ReportsCenter: React.FC = () => {
  const [activeTab, setActiveTab] = useState('comprehensive')
  const [period, setPeriod] = useState('month')
  const [aiModalOpen, setAiModalOpen] = useState(false)
  const [loading, setLoading] = useState(true)
  const [aiInsightsLoading, setAiInsightsLoading] = useState(false)

  const [stats, setStats] = useState<StatsData | null>(null)
  const [oeeOverview, setOeeOverview] = useState<OeeOverview | null>(null)
  const [aiInsights, setAiInsights] = useState<AiInsight[]>([])
  const [mttrTrend, setMttrTrend] = useState<Array<{ date: string; value: number }>>([])
  const [mtbfTrend, setMtbfTrend] = useState<Array<{ date: string; value: number }>>([])

  const getDateRange = useCallback((p: string) => {
    const now = new Date()
    let startDate: string, endDate: string
    switch (p) {
      case 'month':
        startDate = new Date(now.getFullYear(), now.getMonth(), 1).toISOString().slice(0, 10)
        endDate = now.toISOString().slice(0, 10)
        break
      case 'quarter': {
        const q = Math.floor(now.getMonth() / 3)
        startDate = new Date(now.getFullYear(), q * 3, 1).toISOString().slice(0, 10)
        endDate = now.toISOString().slice(0, 10)
        break
      }
      case 'halfyear':
        startDate = new Date(now.getFullYear(), now.getMonth() - 5, 1).toISOString().slice(0, 10)
        endDate = now.toISOString().slice(0, 10)
        break
      case 'year':
        startDate = `${now.getFullYear()}-01-01`
        endDate = now.toISOString().slice(0, 10)
        break
      default:
        startDate = new Date(now.getFullYear(), now.getMonth(), 1).toISOString().slice(0, 10)
        endDate = now.toISOString().slice(0, 10)
    }
    return { startDate, endDate }
  }, [])

  useEffect(() => {
    let cancelled = false
    const fetchData = async () => {
      setLoading(true)
      try {
        const { startDate, endDate } = getDateRange(period)
        const [statsRes, overviewRes, mttrRes, mtbfRes] = await Promise.allSettled([
          performanceApi.getStats(period),
          api.get('/performance/oee/overview'),
          performanceApi.getTrend('mttr', startDate, endDate),
          performanceApi.getTrend('mtbf', startDate, endDate),
        ])

        if (cancelled) return

        if (statsRes.status === 'fulfilled' && statsRes.value) {
          setStats(statsRes.value as unknown as StatsData)
        } else {
          setStats(null)
        }

        if (overviewRes.status === 'fulfilled' && overviewRes.value) {
          setOeeOverview(overviewRes.value as unknown as OeeOverview)
        } else {
          setOeeOverview(null)
        }

        if (mttrRes.status === 'fulfilled' && Array.isArray(mttrRes.value)) {
          setMttrTrend(
            (mttrRes.value as any[]).map((d: any) => ({
              date: d.date || d.time || '',
              value: d.value || d.mttr || 0,
            })),
          )
        } else {
          setMttrTrend([])
        }

        if (mtbfRes.status === 'fulfilled' && Array.isArray(mtbfRes.value)) {
          setMtbfTrend(
            (mtbfRes.value as any[]).map((d: any) => ({
              date: d.date || d.time || '',
              value: d.value || d.mtbf || 0,
            })),
          )
        } else {
          setMtbfTrend([])
        }
      } catch (e) {
        console.error('Failed to fetch report data:', e)
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    fetchData()
    return () => {
      cancelled = true
    }
  }, [period, getDateRange])

  /* 异步加载AI洞察 - 不阻塞图表渲染 */
  useEffect(() => {
    let cancelled = false
    const fetchAiInsights = async () => {
      setAiInsightsLoading(true)
      setAiInsights([])
      try {
        const res = await performanceApi.getAiInsights()
        if (!cancelled && Array.isArray(res)) {
          setAiInsights(res as AiInsight[])
        }
      } catch (e) {
        console.error('Failed to fetch AI insights:', e)
      } finally {
        if (!cancelled) setAiInsightsLoading(false)
      }
    }
    fetchAiInsights()
    return () => {
      cancelled = true
    }
  }, [period])

  /* ── KPI ── */
  const kpis = [
    {
      label: '本期平均OEE',
      value: stats?.oee != null ? `${stats.oee.toFixed(1)}%` : '--',
      trend: stats?.oeeTrend != null ? `${stats.oeeTrend > 0 ? '+' : ''}${stats.oeeTrend.toFixed(1)}%` : '--',
      up: stats?.oeeTrend != null ? stats.oeeTrend >= 0 : true,
      color: '#1677ff',
    },
    {
      label: '本期平均MTBF',
      value: stats?.mtbf != null ? `${stats.mtbf.toFixed(0)}h` : '--',
      trend: stats?.mtbfTrend != null ? `${stats.mtbfTrend > 0 ? '+' : ''}${stats.mtbfTrend.toFixed(0)}h` : '--',
      up: stats?.mtbfTrend != null ? stats.mtbfTrend >= 0 : true,
      color: '#52c41a',
    },
    {
      label: '本期平均MTTR',
      value: stats?.mttr != null ? `${stats.mttr.toFixed(1)}h` : '--',
      trend: stats?.mttrTrend != null ? `${stats.mttrTrend > 0 ? '+' : ''}${stats.mttrTrend.toFixed(1)}h` : '--',
      up: stats?.mttrTrend != null ? stats.mttrTrend <= 0 : true,
      color: '#fa8c16',
    },
    {
      label: '非计划停机次数',
      value: stats?.downtime != null ? `${stats.downtime}次` : '--',
      trend: stats?.downtimeTrend != null ? `${stats.downtimeTrend > 0 ? '+' : ''}${stats.downtimeTrend.toFixed(0)}次` : '--',
      up: stats?.downtimeTrend != null ? stats.downtimeTrend <= 0 : true,
      color: '#ff4d4f',
    },
  ]

  /* ── 图表数据 ── */

  const oeeTrendData = (stats?.oeeTrendData || []).flatMap((d) => [
    { month: d.date, value: d.value, type: 'OEE' },
    { month: d.date, value: 85, type: '目标' },
  ])

  const dualLineData = (() => {
    if (mttrTrend.length === 0 && mtbfTrend.length === 0) return []
    const allDates = [...new Set([...mttrTrend.map((d) => d.date), ...mtbfTrend.map((d) => d.date)])].sort()
    return allDates.flatMap((date) => {
      const mttrItem = mttrTrend.find((d) => d.date === date)
      const mtbfItem = mtbfTrend.find((d) => d.date === date)
      const result: Array<{ month: string; value: number; type: string }> = []
      if (mttrItem) result.push({ month: date, value: mttrItem.value, type: 'MTTR(h)' })
      if (mtbfItem) result.push({ month: date, value: mtbfItem.value / 10, type: 'MTBF(×10h)' })
      return result
    })
  })()

  const zoneBarData = stats?.shopData || []
  const downtimePieData = (stats?.faultTypeDistribution || []).map((d) => ({
    type: d.typeName,
    value: d.count,
  }))

  /* ── 图表配置 ── */

  const oeeLineConfig =
    oeeTrendData.length > 0
      ? {
          data: oeeTrendData,
          xField: 'month',
          yField: 'value',
          colorField: 'type',
          height: 200,
          smooth: true,
          yAxis: { min: 70, max: 95 },
          color: ['#1677ff', '#faad14'],
          lineStyle: (d: any) =>
            d.type === '目标' ? { lineDash: [4, 4], lineWidth: 1.5 } : { lineWidth: 2.5 },
          point: { sizeField: 3 },
          interaction: { tooltip: { marker: false } },
        }
      : null

  const dualLineConfig =
    dualLineData.length > 0
      ? {
          data: dualLineData,
          xField: 'month',
          yField: 'value',
          colorField: 'type',
          height: 200,
          smooth: true,
          color: ['#ff7875', '#52c41a'],
          point: { sizeField: 3 },
          interaction: { tooltip: { marker: false } },
        }
      : null

  const barConfig =
    zoneBarData.length > 0
      ? {
          data: zoneBarData,
          xField: 'zone',
          yField: 'value',
          colorField: 'type',
          height: 200,
          yAxis: { min: 60, max: 100 },
          color: ['#1677ff'],
          style: { radiusTopLeft: 4, radiusTopRight: 4 },
          interaction: { tooltip: { marker: false } },
        }
      : null

  const pieConfig =
    downtimePieData.length > 0
      ? {
          data: downtimePieData,
          angleField: 'value',
          colorField: 'type',
          height: 200,
          innerRadius: 0.55,
          color: ['#4096ff', '#ff7875', '#ffc53d', '#95de64', '#d9d9d9'],
          label: false as const,
          interaction: { tooltip: { marker: false } },
        }
      : null

  /* ── 设备表格 ── */
  const tableData = (oeeOverview?.equipmentList || []).map((e) => ({
    id: e.equipmentId,
    code: e.equipmentCode,
    name: e.equipmentName,
    availability: e.availabilityRate,
    performance: e.performanceRate,
    quality: e.qualityRate,
    oee: e.oeeRate,
  }))

  const columns = [
    {
      title: '设备编码',
      dataIndex: 'code',
      key: 'code',
      width: 120,
      render: (v: string) => <span style={{ fontFamily: 'monospace' }}>{v}</span>,
    },
    { title: '名称', dataIndex: 'name', key: 'name', width: 120 },
    {
      title: '可用率%',
      dataIndex: 'availability',
      key: 'avail',
      width: 80,
      render: (v: number) => (v != null ? v.toFixed(1) : '--'),
    },
    {
      title: '性能率%',
      dataIndex: 'performance',
      key: 'perf',
      width: 80,
      render: (v: number) => (v != null ? v.toFixed(1) : '--'),
    },
    {
      title: '质量率%',
      dataIndex: 'quality',
      key: 'quality',
      width: 80,
      render: (v: number) => (v != null ? v.toFixed(1) : '--'),
    },
    {
      title: 'OEE%',
      dataIndex: 'oee',
      key: 'oee',
      width: 80,
      render: (v: number) =>
        v != null ? (
          <span style={{ fontWeight: 700, color: v >= 85 ? '#52c41a' : v >= 70 ? '#fa8c16' : '#ff4d4f' }}>
            {v.toFixed(1)}%
          </span>
        ) : (
          '--'
        ),
    },
  ]

  /* ── Tabs ── */
  const tabItems = [
    { key: 'comprehensive', label: '综合效能报表' },
    { key: 'fault', label: '故障分析报表' },
    { key: 'maintenance', label: '维修工时报表' },
    { key: 'spare', label: '备件消耗报表' },
    { key: 'custom', label: '自定义报表' },
  ]

  /* ── AI Banner ── */
  const aiBannerText = (() => {
    if (!stats || stats.oee == null) return ''
    const parts: string[] = []
    if (stats.oeeTrend != null) {
      parts.push(`OEE本期${stats.oeeTrend >= 0 ? '提升' : '下降'}${Math.abs(stats.oeeTrend).toFixed(1)}%`)
    }
    if (zoneBarData.length > 0) {
      const lowest = zoneBarData.reduce((min, d) => (d.value < min.value ? d : min), zoneBarData[0])
      parts.push(`${lowest.zone}偏低(${lowest.value}%)是主要短板`)
    }
    return parts.length > 0 ? parts.join('，') + '，建议重点关注低效区域维保排程。' : ''
  })()

  /* ── 导出 ── */
  const handleExportExcel = async () => {
    try {
      const templates = await reportApi.getTemplates('PERFORMANCE')
      if (templates && templates.length > 0) {
        message.info('正在生成报表，请稍候...')
        const result = await reportApi.generateReport({ templateId: templates[0].id, format: 'XLSX' })
        if (result?.fileUrl) {
          window.open(result.fileUrl)
          return
        }
      }
      message.warning('暂无可用的报表模板，请先创建报表模板')
    } catch {
      message.error('导出失败')
    }
  }

  const handleExportPdf = async () => {
    try {
      const templates = await reportApi.getTemplates('PERFORMANCE')
      if (templates && templates.length > 0) {
        message.info('正在生成PDF报表，请稍候...')
        const result = await reportApi.generateReport({ templateId: templates[0].id, format: 'PDF' })
        if (result?.fileUrl) {
          window.open(result.fileUrl)
          return
        }
      }
      message.warning('暂无可用的报表模板，请先创建报表模板')
    } catch {
      message.error('导出失败')
    }
  }

  const handleDownloadCsv = () => {
    if (tableData.length === 0) {
      message.warning('暂无数据可导出')
      return
    }
    const headers = ['设备编码', '名称', '可用率%', '性能率%', '质量率%', 'OEE%']
    const rows = tableData.map((d) => [
      d.code,
      d.name,
      d.availability?.toFixed(1) ?? '',
      d.performance?.toFixed(1) ?? '',
      d.quality?.toFixed(1) ?? '',
      d.oee?.toFixed(1) ?? '',
    ])
    const csv = [headers.join(','), ...rows.map((r) => r.join(','))].join('\n')
    const blob = new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `设备效能明细_${period}.csv`
    a.click()
    URL.revokeObjectURL(url)
  }

  return (
    <div className={styles.container}>
      {/* 页头 + 筛选 */}
      <div className={styles.pageHeader}>
        <div>
          <div className={styles.pageTitle}>报表中心</div>
          <div className={styles.pageSub}>设备效能、运维效率、故障分析多维报表，支持自定义导出</div>
        </div>
        <div className={styles.pageActions}>
          <Select
            value={period}
            onChange={setPeriod}
            style={{ width: 140 }}
            options={[
              { value: 'month', label: '本月' },
              { value: 'quarter', label: '本季度' },
              { value: 'halfyear', label: '近半年' },
              { value: 'year', label: '本年度' },
            ]}
          />
          <Button icon={<FileExcelOutlined />} onClick={handleExportExcel}>
            导出Excel
          </Button>
          <Button icon={<FilePdfOutlined />} onClick={handleExportPdf}>
            导出PDF
          </Button>
          <Button type="primary" icon={<RobotOutlined />} onClick={() => setAiModalOpen(true)}>
            AI生成分析报告
          </Button>
        </div>
      </div>

      {/* KPI */}
      <div className={styles.kpiRow}>
        {kpis.map((k, i) => (
          <div key={i} className={styles.kpiCard} style={{ borderLeft: `3px solid ${k.color}` }}>
            <div className={styles.kpiLabel}>{k.label}</div>
            <div className={styles.kpiValue} style={{ color: k.color }}>
              {k.value}
            </div>
            <div className={styles.kpiTrend} style={{ color: k.up ? '#52c41a' : '#ff4d4f' }}>
              {k.up ? <ArrowUpOutlined /> : <ArrowDownOutlined />} {k.trend}
            </div>
          </div>
        ))}
      </div>

      {/* AI分析Banner */}
      {aiInsightsLoading ? (
        <Alert
          className={styles.aiBanner}
          type="info"
          showIcon
          icon={<RobotOutlined spin />}
          message={<span><strong>AI分析摘要：</strong>正在生成分析报告，请稍候...</span>}
        />
      ) : aiBannerText ? (
        <Alert
          className={styles.aiBanner}
          type="info"
          showIcon
          icon={<RobotOutlined />}
          message={
            <span>
              <strong>AI分析摘要：</strong> {aiBannerText}
              <a style={{ marginLeft: 8 }} onClick={() => setAiModalOpen(true)}>
                查看完整报告 &rarr;
              </a>
            </span>
          }
          closable
        />
      ) : null}

      {/* Tab 切换 */}
      <Card className={styles.mainCard}>
        <div className={styles.tabBar}>
          {tabItems.map((tab) => (
            <div
              key={tab.key}
              className={`${styles.tab} ${activeTab === tab.key ? styles.tabActive : ''}`}
              onClick={() => setActiveTab(tab.key)}
            >
              {tab.label}
            </div>
          ))}
        </div>

        {/* 综合效能报表 */}
        {activeTab === 'comprehensive' && (
          <Spin spinning={loading}>
            <div>
              <div className={styles.chartGrid}>
                <Card className={styles.chartCard} title="OEE趋势">
                  {oeeLineConfig ? <Line {...oeeLineConfig} /> : <Empty description="暂无趋势数据" />}
                </Card>
                <Card className={styles.chartCard} title="MTTR/MTBF趋势">
                  {dualLineConfig ? <Line {...dualLineConfig} /> : <Empty description="暂无趋势数据" />}
                </Card>
                <Card className={styles.chartCard} title="车间OEE对比">
                  {barConfig ? <Bar {...barConfig} /> : <Empty description="暂无对比数据" />}
                </Card>
                <Card className={styles.chartCard} title="停机分布">
                  {pieConfig ? <Pie {...pieConfig} /> : <Empty description="暂无分布数据" />}
                </Card>
              </div>
              <div style={{ marginTop: 16 }}>
                <div
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    marginBottom: 12,
                  }}
                >
                  <strong>设备效能明细</strong>
                  <Button size="small" icon={<DownloadOutlined />} onClick={handleDownloadCsv}>
                    下载CSV
                  </Button>
                </div>
                <Table
                  dataSource={tableData}
                  columns={columns}
                  rowKey="id"
                  pagination={false}
                  size="small"
                  locale={{ emptyText: <Empty description="暂无设备效能数据" /> }}
                />
              </div>
            </div>
          </Spin>
        )}

        {/* 其他Tab占位 */}
        {activeTab !== 'comprehensive' && (
          <div style={{ textAlign: 'center', padding: 60, color: '#8c8c8c' }}>
            {tabItems.find((t) => t.key === activeTab)?.label}（数据接入中）
          </div>
        )}
      </Card>

      {/* AI分析报告弹窗 */}
      <Modal
        title="AI分析报告"
        open={aiModalOpen}
        onCancel={() => setAiModalOpen(false)}
        width={640}
        footer={<Button onClick={() => setAiModalOpen(false)}>关闭</Button>}
      >
        {aiInsightsLoading ? (
          <div style={{ textAlign: 'center', padding: '40px 0' }}>
            <Spin size="large" tip="AI正在分析数据，请稍候..." />
          </div>
        ) : aiInsights.length > 0 ? (
          <>
            <div className={styles.aiSection}>
              <div className={styles.aiSectionTitle}>AI智能洞察</div>
              <ul className={styles.aiList}>
                {aiInsights.map((insight, i) => (
                  <li key={i}>
                    <Tag
                      color={
                        insight.type === 'danger' ? 'red' : insight.type === 'warning' ? 'orange' : 'blue'
                      }
                    >
                      {insight.type === 'danger' ? '紧急' : insight.type === 'warning' ? '警告' : '建议'}
                    </Tag>
                    {insight.title}：{insight.content}
                  </li>
                ))}
              </ul>
            </div>
            <div className={styles.aiSection}>
              <div className={styles.aiSectionTitle}>优化建议</div>
              <div className={styles.aiSuggestions}>
                {aiInsights.map((insight, i) => (
                  <div
                    key={i}
                    className={styles.aiSuggestion}
                    style={{
                      borderLeftColor:
                        insight.type === 'danger' ? '#ff4d4f' : insight.type === 'warning' ? '#fa8c16' : '#1677ff',
                    }}
                  >
                    <Tag
                      color={
                        insight.type === 'danger' ? 'red' : insight.type === 'warning' ? 'orange' : 'blue'
                      }
                    >
                      {insight.type === 'danger' ? '紧急' : insight.type === 'warning' ? '建议' : '计划'}
                    </Tag>
                    {insight.content}
                  </div>
                ))}
              </div>
            </div>
          </>
        ) : (
          <Empty description="暂无AI分析数据" />
        )}
      </Modal>
    </div>
  )
}

export default ReportsCenter
