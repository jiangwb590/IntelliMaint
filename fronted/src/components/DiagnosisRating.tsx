import React, { useState } from 'react'
import { Rate, Button, Input, Space, Typography, message } from 'antd'
import { CheckCircleOutlined } from '@ant-design/icons'
import { faultCaseApi } from '@/services/faultCaseApi'

const { Text } = Typography
const { TextArea } = Input

interface Props {
  caseId: string
  currentRating?: number
  onRated?: () => void
}

const DiagnosisRating: React.FC<Props> = ({ caseId, currentRating, onRated }) => {
  const [rating, setRating] = useState<number>(0)
  const [comment, setComment] = useState('')
  const [submitting, setSubmitting] = useState(false)

  const alreadyRated = (currentRating !== undefined && currentRating > 0)

  const handleSubmit = async () => {
    if (!rating) {
      message.warning('请先选择评分')
      return
    }
    setSubmitting(true)
    try {
      await faultCaseApi.rateDiagnosis(caseId, rating, comment || undefined)
      message.success('评分提交成功')
      onRated?.()
    } catch (e: any) {
      message.error(e?.message || '评分提交失败')
    } finally {
      setSubmitting(false)
    }
  }

  if (alreadyRated) {
    return (
      <div style={{ padding: '12px 0', borderTop: '1px solid #f0f0f0' }}>
        <Text type="secondary" style={{ fontSize: 12 }}>评价诊断结果</Text>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginTop: 6 }}>
          <Rate disabled value={currentRating} style={{ color: '#bfbfbf', fontSize: 16 }} />
          <Text type="secondary" style={{ fontSize: 12 }}>
            <CheckCircleOutlined style={{ marginRight: 4 }} />
            已评分，感谢反馈
          </Text>
        </div>
      </div>
    )
  }

  return (
    <div style={{ padding: '12px 0', borderTop: '1px solid #f0f0f0' }}>
      <Text type="secondary" style={{ fontSize: 12, display: 'block', marginBottom: 8 }}>
        评价诊断结果
      </Text>
      <Space direction="vertical" style={{ width: '100%' }} size={8}>
        <Rate value={rating} onChange={setRating} />
        <TextArea
          value={comment}
          onChange={(e) => setComment(e.target.value)}
          placeholder="评论（可选）"
          rows={2}
          style={{ resize: 'none' }}
        />
        <Button
          type="primary"
          size="small"
          loading={submitting}
          disabled={!rating}
          onClick={handleSubmit}
        >
          提交评分
        </Button>
      </Space>
    </div>
  )
}

export default DiagnosisRating
