import React, { useEffect, useState, useCallback } from 'react'
import { Card, Row, Col, Statistic, DatePicker, Spin, Empty, Select, Button, Space, Tooltip } from 'antd'
import {
  ArrowUpOutlined,
  ArrowDownOutlined,
  MessageOutlined,
  UserOutlined,
  ThunderboltOutlined,
  DollarOutlined,
  LineChartOutlined,
  BarChartOutlined,
  PieChartOutlined,
  ReloadOutlined,
  InfoCircleOutlined,
} from '@ant-design/icons'
import ReactECharts from 'echarts-for-react'
import * as echarts from 'echarts'
import dayjs from 'dayjs'
import { analyticsApi, DashboardOverview, TimeSeriesData, ModelUsageStats, ConversationStats, CostStats } from '@/services/analyticsApi'
import { useAuthStore } from '@/store/authStore'
import styles from './AppStatistics.module.css'

const { RangePicker } = DatePicker
const { Option } = Select

interface AppStatisticsProps {
  appId: string
}

// 日期范围类型
type DateRangeType = '7d' | '30d' | '90d' | 'custom'

const AppStatistics: React.FC<AppStatisticsProps> = ({ appId }) => {
  const workspaceId = useAuthStore((state) => state.workspaceId) || useAuthStore.getState().user?.id || ''
  
  // 加载状态
  const [loading, setLoading] = useState(false)
  
  // 日期范围
  const [dateRangeType, setDateRangeType] = useState<DateRangeType>('7d')
  const [dateRange, setDateRange] = useState<[dayjs.Dayjs, dayjs.Dayjs]>([
    dayjs().subtract(7, 'day'),
    dayjs()
  ])
  
  // 统计数据
  const [overview, setOverview] = useState<DashboardOverview | null>(null)
  const [tokenTrend, setTokenTrend] = useState<TimeSeriesData | null>(null)
  const [apiCallsTrend, setApiCallsTrend] = useState<TimeSeriesData | null>(null)
  const [activeUserTrend, setActiveUserTrend] = useState<TimeSeriesData | null>(null)
  const [modelUsage, setModelUsage] = useState<ModelUsageStats | null>(null)
  const [conversationStats, setConversationStats] = useState<ConversationStats | null>(null)
  const [conversationTrend, setConversationTrend] = useState<TimeSeriesData | null>(null)
  const [costStats, setCostStats] = useState<CostStats | null>(null)

  // 计算日期范围
  const getDateRange = useCallback(() => {
    const end = dayjs()
    let start: dayjs.Dayjs
    
    switch (dateRangeType) {
      case '7d':
        start = end.subtract(7, 'day')
        break
      case '30d':
        start = end.subtract(30, 'day')
        break
      case '90d':
        start = end.subtract(90, 'day')
        break
      case 'custom':
        return {
          start: dateRange[0].format('YYYY-MM-DD'),
          end: dateRange[1].format('YYYY-MM-DD')
        }
      default:
        start = end.subtract(7, 'day')
    }
    
    return {
      start: start.format('YYYY-MM-DD'),
      end: end.format('YYYY-MM-DD')
    }
  }, [dateRangeType, dateRange])

  // 加载统计数据
  const loadStatistics = useCallback(async () => {
    if (!appId || !workspaceId) return
    
    setLoading(true)
    const { start, end } = getDateRange()
    
    try {
      // 并行加载所有统计数据
      const [
        overviewRes,
        tokenTrendRes,
        apiCallsRes,
        activeUsersRes,
        modelUsageRes,
        conversationStatsRes,
        conversationTrendRes,
        costStatsRes,
      ] = await Promise.all([
        analyticsApi.getAppDashboardOverview(appId, workspaceId),
        analyticsApi.getAppTokenUsageTrend(appId, workspaceId, start, end),
        analyticsApi.getAppApiCallsTrend(appId, workspaceId, start, end),
        analyticsApi.getAppActiveUserTrend(appId, workspaceId, start, end),
        analyticsApi.getAppModelUsageStats(appId, workspaceId, start, end),
        analyticsApi.getAppConversationStats(appId, workspaceId, start, end),
        analyticsApi.getAppConversationTrend(appId, workspaceId, start, end),
        analyticsApi.getAppCostStats(appId, workspaceId, start, end),
      ])
      
      setOverview(overviewRes)
      setTokenTrend(tokenTrendRes)
      setApiCallsTrend(apiCallsRes)
      setActiveUserTrend(activeUsersRes)
      setModelUsage(modelUsageRes)
      setConversationStats(conversationStatsRes)
      setConversationTrend(conversationTrendRes)
      setCostStats(costStatsRes)
    } catch (error) {
      console.error('Failed to load statistics:', error)
    } finally {
      setLoading(false)
    }
  }, [appId, workspaceId, getDateRange])

  // 初始加载和日期变化时重新加载
  useEffect(() => {
    loadStatistics()
  }, [loadStatistics])

  // 处理日期范围变化
  const handleDateRangeTypeChange = (type: DateRangeType) => {
    setDateRangeType(type)
    if (type !== 'custom') {
      loadStatistics()
    }
  }

  // 处理自定义日期范围变化
  const handleCustomDateChange = (dates: [dayjs.Dayjs | null, dayjs.Dayjs | null] | null) => {
    if (dates && dates[0] && dates[1]) {
      setDateRange([dates[0], dates[1]])
    }
  }

  // Token 趋势图表配置
  const tokenTrendOption = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'cross' }
    },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: tokenTrend?.data.map(d => dayjs(d.date).format('MM-DD')) || [],
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { color: '#666' }
    },
    yAxis: {
      type: 'value',
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { color: '#666' },
      splitLine: { lineStyle: { color: '#f0f0f0' } }
    },
    series: [{
      name: 'Token 使用量',
      type: 'line',
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      sampling: 'average',
      itemStyle: { color: '#1890ff' },
      areaStyle: {
        color: new (echarts as any).graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(24, 144, 255, 0.3)' },
          { offset: 1, color: 'rgba(24, 144, 255, 0.05)' }
        ])
      },
      data: tokenTrend?.data.map(d => d.value) || []
    }]
  }

  // API 调用趋势图表配置
  const apiCallsOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: apiCallsTrend?.data.map(d => dayjs(d.date).format('MM-DD')) || [],
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { color: '#666' }
    },
    yAxis: {
      type: 'value',
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { color: '#666' },
      splitLine: { lineStyle: { color: '#f0f0f0' } }
    },
    series: [{
      name: 'API 调用次数',
      type: 'bar',
      barWidth: '60%',
      itemStyle: {
        color: new (echarts as any).graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#52c41a' },
          { offset: 1, color: '#95de64' }
        ]),
        borderRadius: [4, 4, 0, 0]
      },
      data: apiCallsTrend?.data.map(d => d.value) || []
    }]
  }

  // 活跃用户趋势图表配置
  const activeUserOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: activeUserTrend?.data.map(d => dayjs(d.date).format('MM-DD')) || [],
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { color: '#666' }
    },
    yAxis: {
      type: 'value',
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { color: '#666' },
      splitLine: { lineStyle: { color: '#f0f0f0' } }
    },
    series: [{
      name: '活跃用户数',
      type: 'line',
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      itemStyle: { color: '#722ed1' },
      lineStyle: { width: 3 },
      areaStyle: {
        color: new (echarts as any).graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(114, 46, 209, 0.3)' },
          { offset: 1, color: 'rgba(114, 46, 209, 0.05)' }
        ])
      },
      data: activeUserTrend?.data.map(d => d.value) || []
    }]
  }

  // 模型使用分布图表配置
  const modelUsageOption = {
    tooltip: {
      trigger: 'item',
      formatter: '{a} <br/>{b}: {c} ({d}%)'
    },
    legend: {
      orient: 'vertical',
      right: 10,
      top: 'center',
      data: modelUsage?.modelStats.map(m => m.modelName) || []
    },
    series: [{
      name: '模型使用',
      type: 'pie',
      radius: ['50%', '70%'],
      center: ['40%', '50%'],
      avoidLabelOverlap: false,
      itemStyle: {
        borderRadius: 10,
        borderColor: '#fff',
        borderWidth: 2
      },
      label: { show: false },
      emphasis: {
        label: {
          show: true,
          fontSize: 16,
          fontWeight: 'bold'
        }
      },
      labelLine: { show: false },
      data: modelUsage?.modelStats.map(m => ({
        value: m.callCount,
        name: m.modelName
      })) || []
    }]
  }

  // 对话趋势图表配置
  const conversationTrendOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: conversationTrend?.data.map(d => dayjs(d.date).format('MM-DD')) || [],
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { color: '#666' }
    },
    yAxis: {
      type: 'value',
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { color: '#666' },
      splitLine: { lineStyle: { color: '#f0f0f0' } }
    },
    series: [{
      name: '对话数',
      type: 'line',
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      itemStyle: { color: '#fa8c16' },
      lineStyle: { width: 3 },
      data: conversationTrend?.data.map(d => d.value) || []
    }]
  }

  // 成本趋势图表配置
  const costTrendOption = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params: any) => {
        const data = params[0];
        return `${data.name}<br/>成本: ¥${(data.value / 100).toFixed(2)}`;
      }
    },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: costStats?.dailyCost.data.map(d => dayjs(d.date).format('MM-DD')) || [],
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { color: '#666' }
    },
    yAxis: {
      type: 'value',
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisLabel: { 
        color: '#666', 
        formatter: (value: number) => `¥${(value / 100).toFixed(0)}` 
      },
      splitLine: { lineStyle: { color: '#f0f0f0' } }
    },
    series: [{
      name: '成本',
      type: 'bar',
      barWidth: '60%',
      itemStyle: {
        color: new (echarts as any).graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#eb2f96' },
          { offset: 1, color: '#ffadd2' }
        ]),
        borderRadius: [4, 4, 0, 0]
      },
      data: costStats?.dailyCost.data.map(d => d.value) || []
    }]
  }

  // 格式化数字
  const formatNumber = (num: number | undefined) => {
    if (num === undefined || num === null) return '-'
    if (num >= 1000000) return (num / 1000000).toFixed(1) + 'M'
    if (num >= 1000) return (num / 1000).toFixed(1) + 'K'
    // 小于1000的数字保留2位小数
    return num.toFixed(2).replace(/\.?0+$/, '')
  }

  // 格式化货币
  const formatCurrency = (num: string | number | undefined) => {
    if (num === undefined || num === null) return '¥-'
    // 如果是字符串，先转为数字
    const value = typeof num === 'string' ? parseFloat(num) : num
    if (isNaN(value)) return '¥-'
    return '¥' + value.toFixed(2)
  }

  return (
    <div className={styles.container}>
      {/* 工具栏 */}
      <Card className={styles.toolbar}>
        <Space size="large">
          <Space>
            <span className={styles.label}>时间范围:</span>
            <Select
              value={dateRangeType}
              onChange={handleDateRangeTypeChange}
              style={{ width: 120 }}
            >
              <Option value="7d">近7天</Option>
              <Option value="30d">近30天</Option>
              <Option value="90d">近90天</Option>
              <Option value="custom">自定义</Option>
            </Select>
          </Space>
          
          {dateRangeType === 'custom' && (
            <Space>
              <RangePicker
                value={dateRange}
                onChange={handleCustomDateChange}
              />
              <Button type="primary" onClick={loadStatistics}>
                查询
              </Button>
            </Space>
          )}
          
          <Button icon={<ReloadOutlined />} onClick={loadStatistics} loading={loading}>
            刷新
          </Button>
        </Space>
      </Card>

      <Spin spinning={loading}>
        {/* 概览卡片 */}
        <Row gutter={[16, 16]} className={styles.overviewRow}>
          <Col xs={24} sm={12} lg={6}>
            <Card className={styles.statCard}>
              <Statistic
                title={
                  <Space>
                    <ThunderboltOutlined style={{ color: '#1890ff' }} />
                    今日 Token 用量
                    <Tooltip title="今日输入和输出 Token 的总和">
                      <InfoCircleOutlined style={{ color: '#999' }} />
                    </Tooltip>
                  </Space>
                }
                value={formatNumber(overview?.todayTokenUsage)}
                suffix={
                  overview?.tokenUsageTrend !== undefined && (
                    <span className={overview.tokenUsageTrend >= 0 ? styles.trendUp : styles.trendDown}>
                      {overview.tokenUsageTrend >= 0 ? <ArrowUpOutlined /> : <ArrowDownOutlined />}
                      {Math.abs(overview.tokenUsageTrend).toFixed(1)}%
                    </span>
                  )
                }
              />
              <div className={styles.statFooter}>
                本周: {formatNumber(overview?.weekTokenUsage)} | 
                本月: {formatNumber(overview?.monthTokenUsage)}
              </div>
            </Card>
          </Col>
          
          <Col xs={24} sm={12} lg={6}>
            <Card className={styles.statCard}>
              <Statistic
                title={
                  <Space>
                    <LineChartOutlined style={{ color: '#52c41a' }} />
                    今日 API 调用
                    <Tooltip title="今日 API 调用总次数">
                      <InfoCircleOutlined style={{ color: '#999' }} />
                    </Tooltip>
                  </Space>
                }
                value={formatNumber(overview?.todayApiCalls)}
                suffix={
                  overview?.apiCallsTrend !== undefined && (
                    <span className={overview.apiCallsTrend >= 0 ? styles.trendUp : styles.trendDown}>
                      {overview.apiCallsTrend >= 0 ? <ArrowUpOutlined /> : <ArrowDownOutlined />}
                      {Math.abs(overview.apiCallsTrend).toFixed(1)}%
                    </span>
                  )
                }
              />
              <div className={styles.statFooter}>
                本周: {formatNumber(overview?.weekApiCalls)} | 
                本月: {formatNumber(overview?.monthApiCalls)}
              </div>
            </Card>
          </Col>
          
          <Col xs={24} sm={12} lg={6}>
            <Card className={styles.statCard}>
              <Statistic
                title={
                  <Space>
                    <UserOutlined style={{ color: '#722ed1' }} />
                    今日活跃用户
                    <Tooltip title="今日独立访客数">
                      <InfoCircleOutlined style={{ color: '#999' }} />
                    </Tooltip>
                  </Space>
                }
                value={formatNumber(overview?.todayDau)}
                suffix={
                  overview?.dauTrend !== undefined && (
                    <span className={overview.dauTrend >= 0 ? styles.trendUp : styles.trendDown}>
                      {overview.dauTrend >= 0 ? <ArrowUpOutlined /> : <ArrowDownOutlined />}
                      {Math.abs(overview.dauTrend).toFixed(1)}%
                    </span>
                  )
                }
              />
              <div className={styles.statFooter}>
                本周活跃: {formatNumber(overview?.weekMau)}
              </div>
            </Card>
          </Col>
          
          <Col xs={24} sm={12} lg={6}>
            <Card className={styles.statCard}>
              <Statistic
                title={
                  <Space>
                    <DollarOutlined style={{ color: '#eb2f96' }} />
                    累计成本
                    <Tooltip title="所选时间范围内的累计成本">
                      <InfoCircleOutlined style={{ color: '#999' }} />
                    </Tooltip>
                  </Space>
                }
                value={formatCurrency(costStats?.totalCost)}
                suffix={
                  costStats?.costTrend !== undefined && (
                    <span className={costStats.costTrend >= 0 ? styles.trendUp : styles.trendDown}>
                      {costStats.costTrend >= 0 ? <ArrowUpOutlined /> : <ArrowDownOutlined />}
                      {Math.abs(costStats.costTrend).toFixed(1)}%
                    </span>
                  )
                }
              />
              <div className={styles.statFooter}>
                日均: {formatCurrency(costStats?.totalCost ? Number(costStats.totalCost) / 7 : 0)}
              </div>
            </Card>
          </Col>
        </Row>

        {/* 对话统计 */}
        <Row gutter={[16, 16]} className={styles.statsRow}>
          <Col xs={24} sm={8}>
            <Card className={styles.miniStatCard}>
              <div className={styles.miniStatIcon} style={{ background: '#e6f7ff', color: '#1890ff' }}>
                <MessageOutlined />
              </div>
              <div className={styles.miniStatContent}>
                <div className={styles.miniStatValue}>{formatNumber(conversationStats?.totalConversations)}</div>
                <div className={styles.miniStatLabel}>总对话数</div>
              </div>
            </Card>
          </Col>
          <Col xs={24} sm={8}>
            <Card className={styles.miniStatCard}>
              <div className={styles.miniStatIcon} style={{ background: '#f6ffed', color: '#52c41a' }}>
                <BarChartOutlined />
              </div>
              <div className={styles.miniStatContent}>
                <div className={styles.miniStatValue}>{formatNumber(conversationStats?.totalMessages)}</div>
                <div className={styles.miniStatLabel}>总消息数</div>
              </div>
            </Card>
          </Col>
          <Col xs={24} sm={8}>
            <Card className={styles.miniStatCard}>
              <div className={styles.miniStatIcon} style={{ background: '#fff2e8', color: '#fa8c16' }}>
                <PieChartOutlined />
              </div>
              <div className={styles.miniStatContent}>
                <div className={styles.miniStatValue}>{formatNumber(conversationStats?.avgMessagesPerConversation)}</div>
                <div className={styles.miniStatLabel}>平均每对话消息数</div>
              </div>
            </Card>
          </Col>
        </Row>

        {/* 图表区域 */}
        <Row gutter={[16, 16]}>
          {/* Token 使用趋势 */}
          <Col xs={24} lg={12}>
            <Card 
              title="Token 使用趋势" 
              className={styles.chartCard}
              extra={<Tooltip title="输入和输出 Token 的总和趋势"><InfoCircleOutlined /></Tooltip>}
            >
              {tokenTrend?.data && tokenTrend.data.length > 0 ? (
                <ReactECharts option={tokenTrendOption} style={{ height: 300 }} />
              ) : (
                <Empty description="暂无数据" />
              )}
            </Card>
          </Col>
          
          {/* API 调用趋势 */}
          <Col xs={24} lg={12}>
            <Card 
              title="API 调用趋势" 
              className={styles.chartCard}
              extra={<Tooltip title="每日 API 调用次数统计"><InfoCircleOutlined /></Tooltip>}
            >
              {apiCallsTrend?.data && apiCallsTrend.data.length > 0 ? (
                <ReactECharts option={apiCallsOption} style={{ height: 300 }} />
              ) : (
                <Empty description="暂无数据" />
              )}
            </Card>
          </Col>
          
          {/* 活跃用户趋势 */}
          <Col xs={24} lg={12}>
            <Card 
              title="活跃用户趋势" 
              className={styles.chartCard}
              extra={<Tooltip title="每日独立活跃用户数"><InfoCircleOutlined /></Tooltip>}
            >
              {activeUserTrend?.data && activeUserTrend.data.length > 0 ? (
                <ReactECharts option={activeUserOption} style={{ height: 300 }} />
              ) : (
                <Empty description="暂无数据" />
              )}
            </Card>
          </Col>
          
          {/* 模型使用分布 */}
          <Col xs={24} lg={12}>
            <Card 
              title="模型使用分布" 
              className={styles.chartCard}
              extra={<Tooltip title="各模型调用次数占比"><InfoCircleOutlined /></Tooltip>}
            >
              {modelUsage?.modelStats && modelUsage.modelStats.length > 0 ? (
                <ReactECharts option={modelUsageOption} style={{ height: 300 }} />
              ) : (
                <Empty description="暂无数据" />
              )}
            </Card>
          </Col>
          
          {/* 对话趋势 */}
          <Col xs={24} lg={12}>
            <Card 
              title="对话趋势" 
              className={styles.chartCard}
              extra={<Tooltip title="每日对话数量变化"><InfoCircleOutlined /></Tooltip>}
            >
              {conversationTrend?.data && conversationTrend.data.length > 0 ? (
                <ReactECharts option={conversationTrendOption} style={{ height: 300 }} />
              ) : (
                <Empty description="暂无数据" />
              )}
            </Card>
          </Col>
          
          {/* 成本趋势 */}
          <Col xs={24} lg={12}>
            <Card 
              title="成本趋势" 
              className={styles.chartCard}
              extra={<Tooltip title="每日成本消耗统计"><InfoCircleOutlined /></Tooltip>}
            >
              {costStats?.dailyCost?.data && costStats.dailyCost.data.length > 0 ? (
                <ReactECharts option={costTrendOption} style={{ height: 300 }} />
              ) : (
                <Empty description="暂无数据" />
              )}
            </Card>
          </Col>
        </Row>
      </Spin>
    </div>
  )
}

export default AppStatistics
