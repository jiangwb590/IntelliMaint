import { useState, useEffect, useMemo } from 'react'
import { Tag, Tooltip } from 'antd'
import { ClockCircleOutlined, PauseCircleOutlined, ExclamationCircleOutlined, CheckCircleOutlined } from '@ant-design/icons'
import { SlaStatusType, SLA_STATUS_LABELS, SLA_STATUS_COLORS } from '../services/schedulingApi'
import styles from './SlaCountdown.module.css'

interface SlaCountdownProps {
  slaStatus?: SlaStatusType
  slaDueTime?: string
  slaRemainingMinutes?: number
  slaDurationMinutes?: number
  compact?: boolean
}

function formatRemaining(minutes: number): string {
  if (minutes <= 0) return '已超时'
  if (minutes < 60) return `${Math.ceil(minutes)}分钟`
  const hours = Math.floor(minutes / 60)
  const mins = Math.ceil(minutes % 60)
  if (hours < 24) return `${hours}小时${mins > 0 ? mins + '分钟' : ''}`
  const days = Math.floor(hours / 24)
  const remainHours = hours % 24
  return `${days}天${remainHours > 0 ? remainHours + '小时' : ''}`
}

function getProgressPercent(remaining: number, total: number): number {
  if (total <= 0) return 0
  const elapsed = total - remaining
  return Math.min(100, Math.max(0, (elapsed / total) * 100))
}

export default function SlaCountdown({
  slaStatus,
  slaDueTime,
  slaRemainingMinutes,
  slaDurationMinutes,
  compact = false
}: SlaCountdownProps) {
  const [now, setNow] = useState(Date.now())

  // 每分钟刷新一次
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 60000)
    return () => clearInterval(timer)
  }, [])

  const remaining = useMemo(() => {
    if (slaRemainingMinutes != null && slaRemainingMinutes >= 0) {
      return slaRemainingMinutes
    }
    if (slaDueTime) {
      const due = new Date(slaDueTime).getTime()
      const diff = (due - now) / 60000
      return Math.max(0, diff)
    }
    return -1
  }, [slaRemainingMinutes, slaDueTime, now])

  const statusIcon = useMemo(() => {
    switch (slaStatus) {
      case 'ACTIVE': return <ClockCircleOutlined />
      case 'PAUSED': return <PauseCircleOutlined />
      case 'BREACHED': return <ExclamationCircleOutlined />
      case 'MET': return <CheckCircleOutlined />
      default: return <ClockCircleOutlined />
    }
  }, [slaStatus])

  const isBreached = slaStatus === 'BREACHED' || (remaining >= 0 && remaining === 0)
  const isWarning = remaining >= 0 && remaining <= 15 && slaStatus === 'ACTIVE'
  const percent = slaDurationMinutes ? getProgressPercent(remaining, slaDurationMinutes) : 0

  if (!slaStatus) {
    return compact ? <span className={styles.noSla}>-</span> : null
  }

  if (compact) {
    return (
      <Tooltip title={`SLA: ${SLA_STATUS_LABELS[slaStatus]} ${remaining >= 0 ? '· 剩余 ' + formatRemaining(remaining) : ''}`}>
        <span className={`${styles.compact} ${isBreached ? styles.breached : ''} ${isWarning ? styles.warning : ''}`}>
          {statusIcon} {remaining >= 0 ? formatRemaining(remaining) : SLA_STATUS_LABELS[slaStatus]}
        </span>
      </Tooltip>
    )
  }

  return (
    <div className={styles.slaCountdown}>
      <div className={styles.slaHeader}>
        <Tag color={SLA_STATUS_COLORS[slaStatus]} icon={statusIcon}>
          {SLA_STATUS_LABELS[slaStatus]}
        </Tag>
        {remaining >= 0 && slaStatus !== 'MET' && (
          <span className={`${styles.remaining} ${isBreached ? styles.breachedText : ''} ${isWarning ? styles.warningText : ''}`}>
            {isBreached ? '已超时' : `剩余 ${formatRemaining(remaining)}`}
          </span>
        )}
        {slaStatus === 'MET' && (
          <span className={styles.metText}>按时完成</span>
        )}
      </div>
      {slaDurationMinutes && remaining >= 0 && slaStatus !== 'MET' && (
        <div className={styles.progressBar}>
          <div
            className={`${styles.progressFill} ${isBreached ? styles.breachedFill : ''} ${isWarning ? styles.warningFill : ''}`}
            style={{ width: `${percent}%` }}
          />
        </div>
      )}
      {slaDueTime && (
        <div className={styles.dueTime}>
          截止: {new Date(slaDueTime).toLocaleString('zh-CN')}
        </div>
      )}
    </div>
  )
}
