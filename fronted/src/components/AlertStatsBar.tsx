import React from 'react';
import { ThunderboltOutlined, BellOutlined, StopOutlined, 
         TeamOutlined, ClockCircleOutlined, AlertOutlined } from '@ant-design/icons';
import { EnhancedAlertStats } from '@/services/predictionApi';
import styles from './AlertStatsBar.module.css';

interface AlertStatsBarProps {
  stats: EnhancedAlertStats | null;
}

const AlertStatsBar: React.FC<AlertStatsBarProps> = ({ stats }) => {
  const items = [
    {
      label: '总告警数',
      value: stats?.total ?? 0,
      className: '',
      icon: <BellOutlined />,
    },
    {
      label: '未确认',
      value: stats?.unacknowledgedCount ?? 0,
      className: 'danger',
      icon: <AlertOutlined />,
    },
    {
      label: '已抑制',
      value: stats?.suppressedCount ?? 0,
      className: 'warning',
      icon: <StopOutlined />,
    },
    {
      label: '活跃告警组',
      value: stats?.activeGroupCount ?? 0,
      className: 'info',
      icon: <TeamOutlined />,
    },
    {
      label: '平均确认(分钟)',
      value: stats?.avgAckTimeMinutes ?? 0,
      className: '',
      icon: <ClockCircleOutlined />,
    },
    {
      label: '风暴检测',
      value: stats?.stormDetected ? '是' : '否',
      className: stats?.stormDetected ? 'danger' : 'success',
      icon: <ThunderboltOutlined />,
    },
  ];

  return (
    <div className={styles.statsBar}>
      {items.map((item) => (
        <div key={item.label} className={`${styles.statCard} ${item.className ? styles[item.className] : ''}`}>
          <div className={styles.statValue}>
            {typeof item.value === 'number' ? item.value : item.value}
          </div>
          <div className={styles.statLabel}>{item.label}</div>
        </div>
      ))}
    </div>
  );
};

export default AlertStatsBar;
