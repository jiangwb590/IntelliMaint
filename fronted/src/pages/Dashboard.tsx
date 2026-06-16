import React, { useState, useEffect } from 'react'
import { Card, Row, Col, Statistic, DatePicker, Typography, Spin, message, Button, Space } from 'antd'
import {
  ArrowUpOutlined,
  ArrowDownOutlined,
  DashboardOutlined,
  MessageOutlined,
  TeamOutlined,
  ThunderboltOutlined,
  RocketOutlined,
} from '@ant-design/icons'
import {
  LineChart,
  Line,
  AreaChart,
  Area,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  BarChart,
  Bar,
  Legend,
} from 'recharts'
import dayjs from 'dayjs'
import type { DashboardStats, TrendData, ModelUsage } from '@/types'
import { faultCaseApi, FaultCaseRoiMetrics } from '@/services/faultCaseApi'
import { analyticsApi, DashboardOverview, CostStats } from '@/services/analyticsApi'
import { useAuthStore } from '@/store/authStore'
import QuickStartGuide from '@/components/QuickStartGuide'
import RoiTrendChart from '@/components/RoiTrendChart'
import styles from './Dashboard.module.css'

const { Title, Text } = Typography
const { RangePicker } = DatePicker

const COLORS = ['#3b82f6', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6']

const Dashboard: React.FC = () => {
  const { workspaceId } = useAuthStore()
  const [loading, setLoading] = useState(false)
  const [dateRange, setDateRange] = useState<[dayjs.Dayjs, dayjs.Dayjs]>([
    dayjs().subtract(7, 'day'),
    dayjs(),
  ])
  const [stats, setStats] = useState<DashboardStats>({
    totalTokens: 0,
    totalCalls: 0,
    activeUsers: 0,
    avgLatency: 0,
  })
  const [overview, setOverview] = useState<DashboardOverview | null>(null)
  const [faultRoiMetrics, setFaultRoiMetrics] = useState<FaultCaseRoiMetrics | null>(null)
  const [roiTrendData, setRoiTrendData] = useState<any[]>([])
  const [roiTimeRange, setRoiTimeRange] = useState<string>('7')
  const [tokenTrend, setTokenTrend] = useState<TrendData[]>([])
  const [apiCallsTrend, setApiCallsTrend] = useState<TrendData[]>([])
  const [modelUsage, setModelUsage] = useState<ModelUsage[]>([])
  const [costStats, setCostStats] = useState<CostStats | null>(null)
  const [tokenTrendPercent, setTokenTrendPercent] = useState<string>('')
  const [apiCallsTrendPercent, setApiCallsTrendPercent] = useState<string>('')
  const [activeUsersTrendPercent, setActiveUsersTrendPercent] = useState<string>('')
  const [showGuide, setShowGuide] = useState(false)

  // 检查是否需要显示新手引导
  useEffect(() => {
    const skipped = localStorage.getItem('quickStartSkipped')
    const completed = localStorage.getItem('quickStartProgress')

    // 首次访问且未跳过且未完成时显示引导
    if (!skipped && !completed) {
      setShowGuide(true)
    }
  }, [])

  const handleRoiTimeRangeChange = (value: string) => {
    setRoiTimeRange(value)
  }

  // 获取统计数据
  const fetchDashboardData = async () => {
    setLoading(true)
    try {
      const wsId = workspaceId || '00000000-0000-0000-0000-000000000001'
      const startDate = dateRange[0].format('YYYY-MM-DD')
      const endDate = dateRange[1].format('YYYY-MM-DD')

      // 并行获取所有数据
      const [overviewData, tokenTrendData, apiTrendData, modelData, costData, roiMetrics] = await Promise.all([
        analyticsApi.getDashboardOverview(wsId).catch(() => null),
        analyticsApi.getTokenUsageTrend(wsId, startDate, endDate).catch(() => null),
        analyticsApi.getApiCallsTrend(wsId, startDate, endDate).catch(() => null),
        analyticsApi.getModelUsageStats(wsId, startDate, endDate).catch(() => null),
        analyticsApi.getCostStats(wsId, startDate, endDate).catch(() => null),
        faultCaseApi.getRoiMetrics({
          startAt: dateRange[0].toISOString(),
          endAt: dateRange[1].toISOString(),
        }).catch(() => null),
      ])

      // 设置概览数据
      if (overviewData) {
        setOverview(overviewData as any)
        setStats({
          totalTokens: (overviewData as any).weekTokenUsage || 0,
          totalCalls: (overviewData as any).weekApiCalls || 0,
          activeUsers: (overviewData as any).weekMau || 0,
          avgLatency: (overviewData as any).avgLatencyMs || 0,
        })
        // 从 overview 中提取趋势百分比
        if ((overviewData as any).tokenUsageTrendPercent != null) {
          setTokenTrendPercent(String((overviewData as any).tokenUsageTrendPercent))
        }
        if ((overviewData as any).apiCallsTrendPercent != null) {
          setApiCallsTrendPercent(String((overviewData as any).apiCallsTrendPercent))
        }
        if ((overviewData as any).activeUsersTrendPercent != null) {
          setActiveUsersTrendPercent(String((overviewData as any).activeUsersTrendPercent))
        }
      }

      // 设置趋势数据，并计算变化百分比
      if (tokenTrendData && (tokenTrendData as any).data) {
        const tData = (tokenTrendData as any).data.map((d: any) => ({
          date: d.date,
          value: d.value,
        }))
        setTokenTrend(tData)
        // 计算趋势百分比：比较最近两天
        if (tData.length >= 2) {
          const last = tData[tData.length - 1].value
          const prev = tData[tData.length - 2].value
          if (prev > 0) {
            const pct = ((last - prev) / prev * 100).toFixed(1)
            setTokenTrendPercent(pct)
          }
        }
      }

      if (apiTrendData && (apiTrendData as any).data) {
        const aData = (apiTrendData as any).data.map((d: any) => ({
          date: d.date,
          value: d.value,
        }))
        setApiCallsTrend(aData)
        if (aData.length >= 2) {
          const last = aData[aData.length - 1].value
          const prev = aData[aData.length - 2].value
          if (prev > 0) {
            const pct = ((last - prev) / prev * 100).toFixed(1)
            setApiCallsTrendPercent(pct)
          }
        }
      }

      // 设置模型使用数据
      if (modelData && (modelData as any).modelStats) {
        setModelUsage((modelData as any).modelStats.map((m: any) => ({
          model: m.modelName,
          provider: 'unknown',
          tokens: m.tokenTotal,
          calls: m.callCount,
          percentage: m.percentage,
        })))
      }

      // 设置成本数据
      if (costData) {
        setCostStats(costData as any)
      }

      if (roiMetrics) {
        setFaultRoiMetrics(roiMetrics as any)
        // Use trend data from API if available, otherwise leave empty
        const trendData = (roiMetrics as any).trendData
        if (trendData && Array.isArray(trendData) && trendData.length > 0) {
          setRoiTrendData(trendData)
        } else {
          setRoiTrendData([])
        }
      }
    } catch (error) {
      console.error('获取统计数据失败:', error)
      // 重置为默认空值
      setStats({
        totalTokens: 0,
        totalCalls: 0,
        activeUsers: 0,
        avgLatency: 0,
      })
      setTokenTrend([])
      setApiCallsTrend([])
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    fetchDashboardData()
  }, [dateRange, workspaceId])

  const formatNumber = (num: number) => {
    if (num >= 1000000) {
      return (num / 1000000).toFixed(1) + 'M'
    }
    if (num >= 1000) {
      return (num / 1000).toFixed(1) + 'K'
    }
    return num.toString()
  }

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div className={styles.headerTitle}>
          <DashboardOutlined className={styles.headerIcon} />
          <Title level={4}>数据看板</Title>
        </div>
        <Space>
          <Button 
            type="primary" 
            icon={<RocketOutlined />}
            onClick={() => setShowGuide(true)}
          >
            快速开始
          </Button>
          <RangePicker
            value={dateRange}
            onChange={(dates) => {
              if (dates) {
                setDateRange([dates[0]!, dates[1]!])
              }
            }}
            className={styles.datePicker}
          />
        </Space>
      </div>

      {/* 新手引导 */}
      <QuickStartGuide
        visible={showGuide}
        onClose={() => setShowGuide(false)}
      />

      <Spin spinning={loading}>
        {/* 统计卡片 */}
        <Row gutter={[16, 16]} className={styles.statsRow}>
          <Col xs={24} sm={12} lg={6}>
            <Card className={styles.statCard}>
              <Statistic
                title={<div className={styles.statTitle}><ThunderboltOutlined /> Token使用量</div>}
                value={formatNumber(stats.totalTokens)}
                precision={0}
                valueStyle={{ color: '#3b82f6' }}
                prefix={<ArrowUpOutlined />}
                suffix={tokenTrendPercent ? <span className={tokenTrendPercent.startsWith('-') ? styles.changeDown : styles.changeUp}>{tokenTrendPercent.startsWith('-') ? '' : '+'}{tokenTrendPercent}%</span> : undefined}
              />
            </Card>
          </Col>
          <Col xs={24} sm={12} lg={6}>
            <Card className={styles.statCard}>
              <Statistic
                title={<div className={styles.statTitle}><MessageOutlined /> API调用次数</div>}
                value={formatNumber(stats.totalCalls)}
                precision={0}
                valueStyle={{ color: '#10b981' }}
                prefix={<ArrowUpOutlined />}
                suffix={apiCallsTrendPercent ? <span className={apiCallsTrendPercent.startsWith('-') ? styles.changeDown : styles.changeUp}>{apiCallsTrendPercent.startsWith('-') ? '' : '+'}{apiCallsTrendPercent}%</span> : undefined}
              />
            </Card>
          </Col>
          <Col xs={24} sm={12} lg={6}>
            <Card className={styles.statCard}>
              <Statistic
                title={<div className={styles.statTitle}><TeamOutlined /> 活跃用户</div>}
                value={stats.activeUsers}
                precision={0}
                valueStyle={{ color: '#f59e0b' }}
                prefix={<ArrowUpOutlined />}
                suffix={activeUsersTrendPercent ? <span className={activeUsersTrendPercent.startsWith('-') ? styles.changeDown : styles.changeUp}>{activeUsersTrendPercent.startsWith('-') ? '' : '+'}{activeUsersTrendPercent}%</span> : undefined}
              />
            </Card>
          </Col>
          <Col xs={24} sm={12} lg={6}>
            <Card className={styles.statCard}>
              <Statistic
                title={<div className={styles.statTitle}><ThunderboltOutlined /> 平均响应时间</div>}
                value={stats.avgLatency}
                precision={0}
                valueStyle={{ color: '#8b5cf6' }}
                suffix={<span className={styles.unit}>ms</span>}
                prefix={<ArrowDownOutlined className={styles.changeDown} />}
              />
            </Card>
          </Col>
        </Row>

        {/*经营指标卡（故障闭环ROI） */}
 {faultRoiMetrics && (
 <Row gutter={[16,16]} className={styles.statsRow}>
 <Col xs={24} sm={12} lg={8}>
 <Card className={styles.statCard}>
 <Statistic title="闭环案例总数" value={faultRoiMetrics.totalCases ||0} valueStyle={{ color: '#3b82f6' }} />
 </Card>
 </Col>
 <Col xs={24} sm={12} lg={8}>
 <Card className={styles.statCard}>
 <Statistic title="平均MTTR(小时)" value={faultRoiMetrics.avgMttrHours ||0} precision={2} valueStyle={{ color: '#10b981' }} />
 </Card>
 </Col>
 <Col xs={24} sm={12} lg={8}>
 <Card className={styles.statCard}>
 <Statistic title="重复故障率(%)" value={faultRoiMetrics.repeatFaultRate ||0} precision={2} valueStyle={{ color: '#f59e0b' }} />
 </Card>
 </Col>
 <Col xs={24} sm={12} lg={8}>
 <Card className={styles.statCard}>
 <Statistic title="超时任务数" value={faultRoiMetrics.overdueTaskCount ||0} valueStyle={{ color: '#ef4444' }} />
 </Card>
 </Col>
 <Col xs={24} sm={12} lg={8}>
 <Card className={styles.statCard}>
 <Statistic title="SOP采纳率(%)" value={faultRoiMetrics.sopAdoptionRate ||0} precision={2} valueStyle={{ color: '#8b5cf6' }} />
 </Card>
 </Col>
 <Col xs={24} sm={12} lg={8}>
 <Card className={styles.statCard}>
 <Statistic title="闭环完成数" value={faultRoiMetrics.closedCases ||0} valueStyle={{ color: '#22c55e' }} />
 </Card>
 </Col>
 </Row>
 )}

        {/* ROI趋势图 */}
        {faultRoiMetrics && faultRoiMetrics.totalCases > 0 && roiTrendData.length > 0 && (
          <Row gutter={[16, 16]} style={{ marginTop: 16 }}>
            <Col span={24}>
              <RoiTrendChart
                data={roiTrendData}
                timeRange={roiTimeRange}
                onTimeRangeChange={handleRoiTimeRangeChange}
              />
            </Col>
          </Row>
        )}

 {/* 图表区域 */}
        <Row gutter={[16, 16]} className={styles.chartsRow}>
          <Col xs={24} lg={16}>
            <Card title="Token使用趋势" className={styles.chartCard}>
              {tokenTrend.length > 0 ? (
                <ResponsiveContainer width="100%" height={300}>
                  <AreaChart data={tokenTrend}>
                    <defs>
                      <linearGradient id="colorTokens" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="5%" stopColor="#3b82f6" stopOpacity={0.8} />
                        <stop offset="95%" stopColor="#3b82f6" stopOpacity={0} />
                      </linearGradient>
                    </defs>
                    <CartesianGrid strokeDasharray="3 3" stroke="#f0f0f0" />
                    <XAxis dataKey="date" tickFormatter={(date) => dayjs(date).format('MM-DD')} />
                    <YAxis />
                    <Tooltip formatter={(value) => [`${value} tokens`, '使用量']} />
                    <Area
                      type="monotone"
                      dataKey="value"
                      stroke="#3b82f6"
                      fillOpacity={1}
                      fill="url(#colorTokens)"
                    />
                  </AreaChart>
                </ResponsiveContainer>
              ) : (
                <div style={{ textAlign: 'center', padding: '100px 0', color: '#999' }}>暂无数据</div>
              )}
            </Card>
          </Col>

          <Col xs={24} lg={8}>
            <Card title="模型使用分布" className={styles.chartCard}>
              {modelUsage.length > 0 ? (
                <ResponsiveContainer width="100%" height={300}>
                  <PieChart>
                    <Pie
                      data={modelUsage}
                      cx="50%"
                      cy="50%"
                      labelLine={false}
                      label={({ model, percentage }) => `${model} ${percentage}%`}
                      outerRadius={80}
                      fill="#8884d8"
                      dataKey="tokens"
                    >
                      {modelUsage.map((entry, index) => (
                        <Cell key={`cell-${index}`} fill={COLORS[index % COLORS.length]} />
                      ))}
                    </Pie>
                    <Tooltip />
                  </PieChart>
                </ResponsiveContainer>
              ) : (
                <div style={{ textAlign: 'center', padding: '100px 0', color: '#999' }}>暂无数据</div>
              )}
            </Card>
          </Col>
        </Row>

        <Row gutter={[16, 16]}>
          <Col xs={24} lg={12}>
            <Card title="API调用趋势" className={styles.chartCard}>
              {apiCallsTrend.length > 0 ? (
                <ResponsiveContainer width="100%" height={250}>
                  <LineChart data={apiCallsTrend}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#f0f0f0" />
                    <XAxis dataKey="date" tickFormatter={(date) => dayjs(date).format('MM-DD')} />
                    <YAxis />
                    <Tooltip />
                    <Legend />
                    <Line
                      type="monotone"
                      dataKey="value"
                      name="调用次数"
                      stroke="#10b981"
                      strokeWidth={2}
                      dot={{ fill: '#10b981' }}
                    />
                  </LineChart>
                </ResponsiveContainer>
              ) : (
                <div style={{ textAlign: 'center', padding: '80px 0', color: '#999' }}>暂无数据</div>
              )}
            </Card>
          </Col>

          <Col xs={24} lg={12}>
            <Card title="模型调用次数对比" className={styles.chartCard}>
              {modelUsage.length > 0 ? (
                <ResponsiveContainer width="100%" height={250}>
                  <BarChart data={modelUsage}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#f0f0f0" />
                    <XAxis dataKey="model" />
                    <YAxis />
                    <Tooltip />
                    <Bar dataKey="calls" name="调用次数" fill="#3b82f6" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              ) : (
                <div style={{ textAlign: 'center', padding: '80px 0', color: '#999' }}>暂无数据</div>
              )}
            </Card>
          </Col>
        </Row>
      </Spin>
    </div>
  )
}

export default Dashboard