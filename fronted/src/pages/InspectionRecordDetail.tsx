import { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { Card, Tag, Spin, Descriptions, Progress, message } from 'antd'
import { ArrowLeftOutlined } from '@ant-design/icons'
import { inspectionApi, recordStatusLabels, checkpointStatusLabels, type RecordDetail } from '../services/inspectionApi'
import styles from './InspectionRecordDetail.module.css'

const statusColors: Record<string, string> = {
  IN_PROGRESS: 'processing',
  COMPLETED: 'success',
  ABORTED: 'error',
}

const checkpointColors: Record<string, string> = {
  PENDING: 'default',
  CHECKED: 'success',
  SKIPPED: 'warning',
  ABNORMAL: 'error',
}

export default function InspectionRecordDetail() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [detail, setDetail] = useState<RecordDetail | null>(null)

  useEffect(() => {
    if (!id) return
    setLoading(true)
    inspectionApi.getInspectionDetail(id)
      .then(data => setDetail(data))
      .catch(() => message.error('获取巡检记录详情失败'))
      .finally(() => setLoading(false))
  }, [id])

  if (loading) {
    return <div className={styles.loading}><Spin size="large" /></div>
  }

  if (!detail) {
    return <div className={styles.container}><Card><p>未找到巡检记录</p></Card></div>
  }

  const progressPercent = detail.totalCheckpoints
    ? Math.round((detail.completedCheckpoints || 0) / detail.totalCheckpoints * 100)
    : 0

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div className={styles.headerLeft}>
          <span className={styles.backBtn} onClick={() => navigate('/inspection/records')}>
            <ArrowLeftOutlined /> 返回
          </span>
          <h2 className={styles.title}>{detail.routeName}</h2>
          <Tag color={statusColors[detail.status]}>{recordStatusLabels[detail.status]}</Tag>
        </div>
      </div>

      <Card style={{ marginBottom: 24 }}>
        <Descriptions column={4}>
          <Descriptions.Item label="巡检人员">{detail.inspectorName || '-'}</Descriptions.Item>
          <Descriptions.Item label="开始时间">{detail.startedAt || '-'}</Descriptions.Item>
          <Descriptions.Item label="完成时间">{detail.completedAt || '-'}</Descriptions.Item>
          <Descriptions.Item label="异常数">
            {detail.abnormalCount ? (
              <Tag color="error">{detail.abnormalCount}</Tag>
            ) : 0}
          </Descriptions.Item>
        </Descriptions>
        <div className={styles.progressRow}>
          <Progress
            percent={progressPercent}
            style={{ maxWidth: 400, flex: 1 }}
            status={detail.abnormalCount ? 'exception' : undefined}
          />
          <span className={styles.progressText}>
            {detail.completedCheckpoints || 0} / {detail.totalCheckpoints || 0}
          </span>
        </div>
      </Card>

      <Card>
        <h3 className={styles.sectionTitle}>检查点结果</h3>
        <div className={styles.resultList}>
          {detail.results?.map((r, idx) => {
            const seqClass = r.status === 'CHECKED' ? styles.resultSeqChecked
              : r.status === 'ABNORMAL' ? styles.resultSeqAbnormal
              : r.status === 'SKIPPED' ? styles.resultSeqSkipped
              : styles.resultSeqPending

            return (
              <div key={r.id} className={styles.resultCard}>
                <div className={`${styles.resultSeq} ${seqClass}`}>{idx + 1}</div>
                <div className={styles.resultInfo}>
                  <div className={styles.resultName}>
                    {r.equipmentName || `检查点 ${r.sequence}`}
                  </div>
                  <div className={styles.resultMeta}>
                    <Tag color={checkpointColors[r.status]} style={{ fontSize: 11 }}>
                      {checkpointStatusLabels[r.status]}
                    </Tag>
                    {r.remark && <span style={{ marginLeft: 8 }}>{r.remark}</span>}
                  </div>
                  {r.faultCaseId && (
                    <span
                      className={styles.faultLink}
                      onClick={() => navigate(`/fault-command-center`)}
                    >
                      关联故障案例 →
                    </span>
                  )}
                </div>
              </div>
            )
          })}
          {(!detail.results || detail.results.length === 0) && (
            <div style={{ textAlign: 'center', padding: 32, color: 'var(--text-tertiary)' }}>
              暂无检查结果
            </div>
          )}
        </div>
      </Card>
    </div>
  )
}
