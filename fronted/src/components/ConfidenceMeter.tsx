import React from 'react'
import { Progress, Space, Typography, Button } from 'antd'

const { Text } = Typography

interface Props {
  confidence: number
  recommendedPath?: string
  explanation?: string
  autoThreshold?: number
  humanThreshold?: number
  onRediagnose?: () => void
  size?: 'small' | 'default'
}

function strokeColor(confidence: number, autoThreshold: number, humanThreshold: number): string {
  if (confidence >= autoThreshold) return '#52c41a'
  if (confidence >= humanThreshold) return '#fa8c16'
  return '#ff4d4f'
}

function pathLabel(path?: string): { text: string; color: string } | null {
  if (!path) return null
  if (path === 'auto') return { text: '可自动执行', color: '#52c41a' }
  if (path === 'approval') return { text: '建议人工审批', color: '#fa8c16' }
  if (path === 're-diagnose') return { text: '建议复诊', color: '#ff4d4f' }
  return { text: path, color: '#595959' }
}

const ConfidenceMeter: React.FC<Props> = ({
  confidence,
  recommendedPath,
  explanation,
  autoThreshold = 0.8,
  humanThreshold = 0.5,
  onRediagnose,
  size = 'default',
}) => {
  const isSmall = size === 'small'
  const width = isSmall ? 80 : 120
  const color = strokeColor(confidence, autoThreshold, humanThreshold)
  const percent = Math.round(confidence * 100)
  const label = pathLabel(recommendedPath)

  return (
    <Space direction="vertical" align="center" size={isSmall ? 2 : 8} style={{ display: 'inline-flex' }}>
      <Progress
        type="dashboard"
        percent={percent}
        width={width}
        strokeColor={color}
        format={(pct) => <span style={{ color, fontSize: isSmall ? 12 : 16 }}>{pct}%</span>}
      />
      {!isSmall && (
        <Space direction="vertical" align="center" size={4}>
          {label && (
            <Text style={{ color: label.color, fontSize: 13 }}>{label.text}</Text>
          )}
          {explanation && (
            <Text type="secondary" style={{ fontSize: 12, textAlign: 'center', maxWidth: 200 }}>
              {explanation}
            </Text>
          )}
          {onRediagnose && (
            <Button type="link" size="small" onClick={onRediagnose} style={{ padding: 0, height: 'auto' }}>
              重新诊断
            </Button>
          )}
        </Space>
      )}
    </Space>
  )
}

export default ConfidenceMeter
