import React from 'react'
import { Card, Select, Space } from 'antd'
import { LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, Legend } from 'recharts'

interface RoiTrendData {
  date: string
  mttr: number
  repeatRate: number
  closedCases: number
}

interface RoiTrendChartProps {
  data: RoiTrendData[]
  timeRange: string
  onTimeRangeChange: (value: string) => void
}

const RoiTrendChart: React.FC<RoiTrendChartProps> = ({ data, timeRange, onTimeRangeChange }) => {
  return (
    <Card
      title="ROI趋势分析"
      extra={
        <Select value={timeRange} onChange={onTimeRangeChange} style={{ width: 120 }}>
          <Select.Option value="7">最近7天</Select.Option>
          <Select.Option value="30">最近30天</Select.Option>
        </Select>
      }
    >
      <ResponsiveContainer width="100%" height={300}>
        <LineChart data={data}>
          <CartesianGrid strokeDasharray="3 3" />
          <XAxis dataKey="date" />
          <YAxis yAxisId="left" />
          <YAxis yAxisId="right" orientation="right" />
          <Tooltip />
          <Legend />
          <Line yAxisId="left" type="monotone" dataKey="mttr" stroke="#10b981" name="平均MTTR(h)" />
          <Line yAxisId="left" type="monotone" dataKey="repeatRate" stroke="#f59e0b" name="重复故障率(%)" />
          <Line yAxisId="right" type="monotone" dataKey="closedCases" stroke="#3b82f6" name="闭环完成数" />
        </LineChart>
      </ResponsiveContainer>
    </Card>
  )
}

export default RoiTrendChart
