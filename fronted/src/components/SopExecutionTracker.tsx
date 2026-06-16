import React from 'react'
import { Card, Timeline, Progress, Tag, Space, Typography } from 'antd'
import { CheckCircleOutlined, ClockCircleOutlined, SyncOutlined } from '@ant-design/icons'
import dayjs from 'dayjs'

interface SopStep {
  text: string
  done: boolean
  startedAt?: string
  completedAt?: string
}

interface SopExecutionTrackerProps {
  steps: SopStep[]
  progress: number
  onToggleStep: (index: number, checked: boolean) => void
}

const SopExecutionTracker: React.FC<SopExecutionTrackerProps> = ({ steps, progress, onToggleStep }) => {
  return (
    <Card title="SOP执行追踪" extra={<Progress type="circle" percent={progress} width={60} />}>
      <Timeline>
        {steps.map((step, idx) => (
          <Timeline.Item
            key={idx}
            dot={
              step.done ? (
                <CheckCircleOutlined style={{ fontSize: 16, color: '#52c41a' }} />
              ) : (
                <ClockCircleOutlined style={{ fontSize: 16, color: '#faad14' }} />
              )
            }
            color={step.done ? 'green' : 'gray'}
          >
            <Space direction="vertical" size={4}>
              <Space>
                <input
                  type="checkbox"
                  checked={step.done}
                  onChange={(e) => onToggleStep(idx, e.target.checked)}
                />
                <Typography.Text strong={!step.done}>{step.text}</Typography.Text>
                {step.done && <Tag color="success">已完成</Tag>}
              </Space>
              {step.completedAt && (
                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                  完成时间: {dayjs(step.completedAt).format('YYYY-MM-DD HH:mm')}
                </Typography.Text>
              )}
            </Space>
          </Timeline.Item>
        ))}
      </Timeline>
    </Card>
  )
}

export default SopExecutionTracker
