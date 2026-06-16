import { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { Card, Tag, Button, Spin, Descriptions, message } from 'antd'
import { ArrowLeftOutlined, EditOutlined, SendOutlined } from '@ant-design/icons'
import { inspectionApi, frequencyLabels, routeStatusLabels, type RouteDetail } from '../services/inspectionApi'
import styles from './InspectionRouteDetail.module.css'

const statusColors: Record<string, string> = {
  DRAFT: 'default',
  PUBLISHED: 'success',
  DISABLED: 'error',
}

export default function InspectionRouteDetail() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [detail, setDetail] = useState<RouteDetail | null>(null)

  useEffect(() => {
    if (!id) return
    setLoading(true)
    inspectionApi.getRouteDetail(id)
      .then(data => setDetail(data))
      .catch(() => message.error('获取巡检路线详情失败'))
      .finally(() => setLoading(false))
  }, [id])

  if (loading) {
    return <div className={styles.loading}><Spin size="large" /></div>
  }

  if (!detail) {
    return <div className={styles.container}><Card><p>未找到巡检路线</p></Card></div>
  }

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div className={styles.headerLeft}>
          <span className={styles.backBtn} onClick={() => navigate('/inspection/routes')}>
            <ArrowLeftOutlined /> 返回
          </span>
          <h2 className={styles.title}>{detail.name}</h2>
          <Tag color={statusColors[detail.status]}>{routeStatusLabels[detail.status]}</Tag>
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          {detail.status === 'DRAFT' && (
            <Button
              type="primary"
              icon={<SendOutlined />}
              onClick={() => {
                inspectionApi.publishRoute(detail.id)
                  .then(() => { message.success('发布成功'); navigate(0) })
                  .catch(() => message.error('发布失败'))
              }}
            >
              发布
            </Button>
          )}
        </div>
      </div>

      <Card style={{ marginBottom: 24 }}>
        <Descriptions column={4}>
          <Descriptions.Item label="路线编码">{detail.routeCode}</Descriptions.Item>
          <Descriptions.Item label="巡检频率">{frequencyLabels[detail.frequency || ''] || detail.frequency}</Descriptions.Item>
          <Descriptions.Item label="预计耗时">{detail.estimatedDurationMinutes ? `${detail.estimatedDurationMinutes} 分钟` : '-'}</Descriptions.Item>
          <Descriptions.Item label="检查点数">{detail.checkpoints?.length || 0}</Descriptions.Item>
          {detail.customCron && (
            <Descriptions.Item label="Cron 表达式">{detail.customCron}</Descriptions.Item>
          )}
          <Descriptions.Item label="创建时间">{detail.createdAt || '-'}</Descriptions.Item>
        </Descriptions>
        {detail.description && (
          <div style={{ marginTop: 12, color: 'var(--text-secondary)', fontSize: 14 }}>
            {detail.description}
          </div>
        )}
      </Card>

      <Card>
        <h3 className={styles.sectionTitle}>检查点列表</h3>
        <div className={styles.checkpointList}>
          {detail.checkpoints?.map((cp, idx) => (
            <div key={cp.id} className={styles.checkpointCard}>
              <div className={styles.checkpointSeq}>{idx + 1}</div>
              <div className={styles.checkpointInfo}>
                <div className={styles.checkpointName}>
                  {cp.equipmentName || `检查点 ${cp.sequence}`}
                </div>
                <div className={styles.checkpointMeta}>
                  {cp.equipmentCode && <span>编码: {cp.equipmentCode}</span>}
                  {cp.location && <span>位置: {cp.location}</span>}
                  {cp.requiresPhoto && <Tag color="blue" style={{ marginLeft: 4 }}>需拍照</Tag>}
                </div>
                {cp.checkItems && cp.checkItems.length > 0 && (
                  <div className={styles.checkItems}>
                    {cp.checkItems.map((item, i) => (
                      <span key={i} className={styles.checkItemTag}>
                        {item.name}{item.required ? '*' : ''}
                      </span>
                    ))}
                  </div>
                )}
              </div>
            </div>
          ))}
          {(!detail.checkpoints || detail.checkpoints.length === 0) && (
            <div style={{ textAlign: 'center', padding: 32, color: 'var(--text-tertiary)' }}>
              暂无检查点
            </div>
          )}
        </div>
      </Card>
    </div>
  )
}
