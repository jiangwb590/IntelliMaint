import { useMemo } from 'react'
import { Timeline, Tag, Empty } from 'antd'
import {
  PlusOutlined, UserSwitchOutlined, CheckOutlined,
  PlayCircleOutlined, PauseCircleOutlined, AuditOutlined,
  CheckCircleOutlined, SafetyCertificateOutlined, StopOutlined
} from '@ant-design/icons'
import { StatusTransition, WORK_ORDER_STATUS_LABELS, WORK_ORDER_STATUS_COLORS, WorkOrderStatus } from '../services/schedulingApi'
import styles from './WorkOrderTimeline.module.css'

interface WorkOrderTimelineProps {
  transitions: StatusTransition[]
  currentStatus?: WorkOrderStatus
}

const STATUS_ICON_MAP: Record<string, React.ReactNode> = {
  CREATED: <PlusOutlined />,
  ASSIGNED: <UserSwitchOutlined />,
  ACCEPTED: <CheckOutlined />,
  IN_PROGRESS: <PlayCircleOutlined />,
  PENDING_PARTS: <PauseCircleOutlined />,
  PENDING_APPROVAL: <AuditOutlined />,
  COMPLETED: <CheckCircleOutlined />,
  VERIFIED: <SafetyCertificateOutlined />,
  CANCELLED: <StopOutlined />,
}

function formatTime(dateStr: string): string {
  if (!dateStr) return ''
  const d = new Date(dateStr)
  const month = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  const hour = String(d.getHours()).padStart(2, '0')
  const min = String(d.getMinutes()).padStart(2, '0')
  return `${month}-${day} ${hour}:${min}`
}

export default function WorkOrderTimeline({ transitions, currentStatus }: WorkOrderTimelineProps) {
  const items = useMemo(() => {
    if (!transitions || transitions.length === 0) {
      return []
    }
    return transitions.map((t, idx) => {
      const toStatus = t.toStatus as WorkOrderStatus
      const isLatest = idx === transitions.length - 1
      const color = (WORK_ORDER_STATUS_COLORS[toStatus] || 'blue') as 'blue' | 'green' | 'red' | 'orange' | 'default' | 'processing' | 'warning' | 'cyan'

      return {
        key: idx,
        dot: STATUS_ICON_MAP[toStatus] || <CheckOutlined />,
        color: color === 'default' ? 'gray' : color,
        children: (
          <div className={styles.timelineItem}>
            <div className={styles.timelineHeader}>
              <Tag color={color} className={styles.statusTag}>
                {WORK_ORDER_STATUS_LABELS[toStatus] || toStatus}
              </Tag>
              <span className={styles.timelineTime}>{formatTime(t.createdAt)}</span>
            </div>
            {t.fromStatus && (
              <div className={styles.transitionLabel}>
                {WORK_ORDER_STATUS_LABELS[t.fromStatus as WorkOrderStatus] || t.fromStatus}
                {' → '}
                {WORK_ORDER_STATUS_LABELS[toStatus] || toStatus}
              </div>
            )}
            {t.operatorName && (
              <div className={styles.operator}>操作人: {t.operatorName}</div>
            )}
            {t.reason && (
              <div className={styles.reason}>{t.reason}</div>
            )}
          </div>
        ),
      }
    })
  }, [transitions])

  if (items.length === 0) {
    return <Empty description="暂无状态变更记录" image={Empty.PRESENTED_IMAGE_SIMPLE} />
  }

  return (
    <div className={styles.timeline}>
      <Timeline items={items} mode="left" />
    </div>
  )
}
