import React, { useState } from 'react'
import { Card, DatePicker, Button, Statistic, Row, Col, Table, message } from 'antd'
import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, Legend } from 'recharts'
import dayjs from 'dayjs'
import api from '@/services/api'
import KnowledgeGraphView from '@/components/KnowledgeGraphView'

const { RangePicker } = DatePicker

const CaseAnalysis: React.FC = () => {
  const [loading, setLoading] = useState(false)
  const [dateRange, setDateRange] = useState<[dayjs.Dayjs, dayjs.Dayjs]>([
    dayjs().subtract(30, 'day'),
    dayjs()
  ])
  const [analysisData, setAnalysisData] = useState<any>(null)

  const fetchAnalysis = async () => {
    setLoading(true)
    try {
      const data = await api.get('/fault-cases/analysis/similar', {
        params: {
          startAt: dateRange[0].format('YYYY-MM-DDTHH:mm:ss'),
          endAt: dateRange[1].format('YYYY-MM-DDTHH:mm:ss')
        }
      })
      setAnalysisData(data)
      message.success('分析完成')
    } catch (error) {
      message.error('分析失败')
    } finally {
      setLoading(false)
    }
  }

  const chartData = analysisData?.riskLevelDistribution
    ? Object.entries(analysisData.riskLevelDistribution).map(([key, value]) => ({
        name: key,
        count: value
      }))
    : []

  return (
    <div style={{ padding: 24 }}>
      <Card title="案例关联分析">
        <Row gutter={16} style={{ marginBottom: 24 }}>
          <Col span={12}>
            <RangePicker
              value={dateRange}
              onChange={(dates) => dates && setDateRange(dates as [dayjs.Dayjs, dayjs.Dayjs])}
            />
          </Col>
          <Col span={12}>
            <Button type="primary" onClick={fetchAnalysis} loading={loading}>
              开始分析
            </Button>
          </Col>
        </Row>

        {analysisData && (
          <>
            <Row gutter={16} style={{ marginBottom: 24 }}>
              <Col span={8}>
                <Card>
                  <Statistic title="总案例数" value={analysisData.totalCases} />
                </Card>
              </Col>
              <Col span={8}>
                <Card>
                  <Statistic title="故障热点数" value={analysisData.hotspots?.length || 0} />
                </Card>
              </Col>
            </Row>

            <Card title="风险等级分布" style={{ marginBottom: 24 }}>
              <ResponsiveContainer width="100%" height={300}>
                <BarChart data={chartData}>
                  <CartesianGrid strokeDasharray="3 3" />
                  <XAxis dataKey="name" />
                  <YAxis />
                  <Tooltip />
                  <Legend />
                  <Bar dataKey="count" fill="#3b82f6" />
                </BarChart>
              </ResponsiveContainer>
            </Card>

            <Card title="故障热点设备">
              <Table
                dataSource={analysisData.hotspots}
                columns={[
                  { title: '设备ID', dataIndex: 'equipmentId', key: 'equipmentId' },
                  { title: '故障次数', dataIndex: 'count', key: 'count' }
                ]}
                rowKey="equipmentId"
              />
            </Card>
          </>
        )}
      </Card>

      <Card title="知识图谱" style={{ marginTop: 24 }}>
        <KnowledgeGraphView />
      </Card>
    </div>
  )
}

export default CaseAnalysis
