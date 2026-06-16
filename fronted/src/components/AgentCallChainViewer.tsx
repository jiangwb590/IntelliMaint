import React from 'react'
import { Collapse, Progress, Tag, Space, Typography, Empty } from 'antd'
import type { AgentCallRecord, AgentEvidence } from '@/services/faultCaseApi'

const { Text, Paragraph } = Typography

interface Props {
  callChain: AgentCallRecord[]
  debateRounds?: number
  confidence?: number
  explanation?: string
}

const AGENT_NAME_MAP: Record<string, string> = {
  EquipmentExpertAgent: '设备专家',
  CaseAnalystAgent: '案例分析师',
  KnowledgeAgent: '知识库智能体',
}

function agentDisplayName(name: string): string {
  return AGENT_NAME_MAP[name] ?? name
}

function confidenceColor(conf: number): string {
  if (conf >= 0.8) return '#52c41a'
  if (conf >= 0.5) return '#fa8c16'
  return '#ff4d4f'
}

const AgentCallChainViewer: React.FC<Props> = ({ callChain, debateRounds, confidence, explanation }) => {
  if (!callChain || callChain.length === 0) {
    return <Empty description="暂无调用链数据" />
  }

  const items = callChain.map((record, idx) => {
    const color = confidenceColor(record.confidence)
    const displayName = agentDisplayName(record.agentName)
    const visibleEvidence = (record.evidence || []).slice(0, 3)

    return {
      key: String(idx),
      label: (
        <Space size={12} wrap>
          <Text strong>{displayName}</Text>
          <Progress
            percent={Math.round(record.confidence * 100)}
            size="small"
            style={{ width: 120, marginBottom: 0 }}
            strokeColor={color}
            format={(pct) => <span style={{ color }}>{pct}%</span>}
          />
          <Text type="secondary" style={{ fontSize: 12 }}>
            {record.durationMs >= 1000
              ? `${(record.durationMs / 1000).toFixed(1)}s`
              : `${record.durationMs}ms`}
          </Text>
          {record.debateRound !== undefined && record.debateRound > 0 && (
            <Tag color="purple">辩论第{record.debateRound}轮</Tag>
          )}
        </Space>
      ),
      children: (
        <Space direction="vertical" style={{ width: '100%' }} size={8}>
          <div>
            <Text type="secondary" style={{ fontSize: 12 }}>结论</Text>
            <Paragraph style={{ marginBottom: 0, marginTop: 4, wordBreak: 'break-word' }}>{record.conclusion}</Paragraph>
          </div>
          {visibleEvidence.length > 0 && (
            <div style={{ width: '100%' }}>
              <Text type="secondary" style={{ fontSize: 12 }}>证据</Text>
              <Space direction="vertical" style={{ width: '100%', marginTop: 4 }} size={4}>
                {visibleEvidence.map((ev: AgentEvidence, eIdx) => (
                  <div key={eIdx} style={{ width: '100%', display: 'flex', flexDirection: 'column', gap: 4 }}>
                    <Space size={4} wrap>
                      <Tag color="blue">{ev.type}</Tag>
                      <Text type="secondary" style={{ fontSize: 12 }}>{ev.source}</Text>
                    </Space>
                    {ev.excerpt && (
                      <Paragraph 
                        style={{ fontSize: 12, marginBottom: 0, paddingLeft: 8 }}
                        ellipsis={{ tooltip: ev.excerpt, rows: 3 }}
                      >
                        {ev.excerpt}
                      </Paragraph>
                    )}
                  </div>
                ))}
              </Space>
            </div>
          )}
        </Space>
      ),
    }
  })

  return (
    <Space direction="vertical" style={{ width: '100%' }} size={12}>
      {(explanation || (debateRounds !== undefined && debateRounds > 0)) && (
        <Space wrap size={8} align="start" style={{ width: '100%' }}>
          {explanation && (
            <Paragraph type="secondary" style={{ fontSize: 13, marginBottom: 0, wordBreak: 'break-word' }}>{explanation}</Paragraph>
          )}
          {debateRounds !== undefined && debateRounds > 0 && (
            <Tag color="purple">共辩论 {debateRounds} 轮</Tag>
          )}
        </Space>
      )}
      <Collapse items={items} size="small" />
    </Space>
  )
}

export default AgentCallChainViewer
