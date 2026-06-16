import { useMemo } from 'react'
import { Table, Tag, Descriptions, Empty, Card } from 'antd'
import { CheckCircleOutlined, CloseCircleOutlined, ArrowUpOutlined, ArrowDownOutlined } from '@ant-design/icons'
import { VerificationResult, SensorComparison } from '../services/schedulingApi'
import styles from './VerificationPanel.module.css'

interface VerificationPanelProps {
  verificationResult: VerificationResult | null | undefined
  preRepairSnapshot?: {
    healthScore: number | null
    healthLevel: string | null
    snapshotAt: string
  } | null
}

export default function VerificationPanel({ verificationResult, preRepairSnapshot }: VerificationPanelProps) {
  const scoreDiff = useMemo(() => {
    if (!verificationResult?.preRepairScore || !verificationResult?.postRepairScore) return null
    return verificationResult.postRepairScore - verificationResult.preRepairScore
  }, [verificationResult])

  if (!verificationResult) {
    return <Empty description="暂无验证结果" image={Empty.PRESENTED_IMAGE_SIMPLE} />
  }

  const columns = [
    {
      title: '传感器',
      dataIndex: 'sensorName',
      key: 'sensorName',
      width: 130,
      render: (name: string, record: SensorComparison) => name || record.sensorCode
    },
    {
      title: '修前值',
      dataIndex: 'preValue',
      key: 'preValue',
      width: 100,
      render: (v: number | null) => v != null ? v.toFixed(2) : '-',
    },
    {
      title: '修后值',
      dataIndex: 'postValue',
      key: 'postValue',
      width: 100,
      render: (v: number | null) => v != null ? v.toFixed(2) : '-',
    },
    {
      title: '单位',
      dataIndex: 'unit',
      key: 'unit',
      width: 60,
    },
    {
      title: '趋势',
      key: 'trend',
      width: 60,
      render: (_: any, record: SensorComparison) => {
        if (record.preValue == null || record.postValue == null) return '-'
        const diff = record.postValue - record.preValue
        if (Math.abs(diff) < 0.01) return '-'
        return diff > 0
          ? <span className={styles.up}><ArrowUpOutlined /></span>
          : <span className={styles.down}><ArrowDownOutlined /></span>
      }
    },
    {
      title: '状态',
      dataIndex: 'normal',
      key: 'normal',
      width: 80,
      render: (normal: boolean) => (
        <Tag color={normal ? 'green' : 'red'} icon={normal ? <CheckCircleOutlined /> : <CloseCircleOutlined />}>
          {normal ? '正常' : '异常'}
        </Tag>
      ),
    },
  ]

  const abnormalCount = verificationResult.sensorComparisons?.filter(s => !s.normal).length || 0
  const normalCount = verificationResult.sensorComparisons?.filter(s => s.normal).length || 0

  return (
    <div className={styles.panel}>
      <div className={styles.summary}>
        <div className={`${styles.resultCard} ${verificationResult.passed ? styles.passed : styles.failed}`}>
          <div className={styles.resultIcon}>
            {verificationResult.passed ? <CheckCircleOutlined /> : <CloseCircleOutlined />}
          </div>
          <div className={styles.resultText}>
            <div className={styles.resultLabel}>验证结果</div>
            <div className={styles.resultValue}>{verificationResult.passed ? '通过' : '不通过'}</div>
          </div>
        </div>

        <div className={styles.scoreCards}>
          <div className={styles.scoreCard}>
            <div className={styles.scoreLabel}>修前评分</div>
            <div className={styles.scoreValue}>
              {verificationResult.preRepairScore != null ? verificationResult.preRepairScore.toFixed(1) : '-'}
            </div>
          </div>
          <div className={styles.scoreCard}>
            <div className={styles.scoreLabel}>修后评分</div>
            <div className={`${styles.scoreValue} ${scoreDiff != null && scoreDiff > 0 ? styles.improved : ''}`}>
              {verificationResult.postRepairScore != null ? verificationResult.postRepairScore.toFixed(1) : '-'}
            </div>
            {scoreDiff != null && (
              <div className={`${styles.scoreDiff} ${scoreDiff > 0 ? styles.positive : styles.negative}`}>
                {scoreDiff > 0 ? '+' : ''}{scoreDiff.toFixed(1)}
              </div>
            )}
          </div>
          <div className={styles.scoreCard}>
            <div className={styles.scoreLabel}>传感器状态</div>
            <div className={styles.sensorStats}>
              <span className={styles.normalCount}>{normalCount} 正常</span>
              {abnormalCount > 0 && (
                <span className={styles.abnormalCount}>{abnormalCount} 异常</span>
              )}
            </div>
          </div>
        </div>
      </div>

      {verificationResult.verifierName && (
        <Descriptions column={2} size="small" className={styles.verifierInfo}>
          <Descriptions.Item label="验证人">{verificationResult.verifierName}</Descriptions.Item>
          <Descriptions.Item label="验证时间">
            {verificationResult.verifiedAt ? new Date(verificationResult.verifiedAt).toLocaleString('zh-CN') : '-'}
          </Descriptions.Item>
          {verificationResult.verifierComments && (
            <Descriptions.Item label="验证意见" span={2}>{verificationResult.verifierComments}</Descriptions.Item>
          )}
        </Descriptions>
      )}

      {verificationResult.sensorComparisons && verificationResult.sensorComparisons.length > 0 && (
        <Table<SensorComparison>
          columns={columns}
          dataSource={verificationResult.sensorComparisons}
          rowKey="sensorCode"
          size="small"
          pagination={false}
          className={styles.sensorTable}
        />
      )}
    </div>
  )
}
