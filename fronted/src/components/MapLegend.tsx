import React from 'react';
import { HEALTH_COLORS, MARKER_TYPE_SVG_PATHS } from '@/services/factoryMapApi';
import styles from './MapLegend.module.css';

const HEALTH_ITEMS = [
  { color: HEALTH_COLORS.healthy, label: '健康 (≥80)' },
  { color: HEALTH_COLORS.warning, label: '关注 (60-79)' },
  { color: HEALTH_COLORS.critical, label: '危险 (<60)' },
  { color: HEALTH_COLORS.unknown, label: '无数据' },
];

const DEVICE_TYPE_LABELS: Record<string, string> = {
  CNC: '数控',
  MACHINE: '机床',
  PUMP: '泵',
  ROBOT: '机器人',
  CONVEYOR: '传送带',
  GENERIC: '通用',
};

const MapLegend: React.FC = () => {
  return (
    <div className={styles.legend}>
      <div className={styles.column}>
        <div className={styles.sectionTitle}>健康状态</div>
        <div className={styles.items}>
          {HEALTH_ITEMS.map(item => (
            <div key={item.label} className={styles.item}>
              <span className={styles.dot} style={{ background: item.color }} />
              <span>{item.label}</span>
            </div>
          ))}
          {/* 告警指示 */}
          <div className={styles.item}>
            <span className={styles.alertDot}>
              <span className={styles.alertDotInner} />
            </span>
            <span>告警中</span>
          </div>
        </div>
      </div>
      <div className={styles.columnDivider} />
      <div className={styles.column}>
        <div className={styles.sectionTitle}>设备类型</div>
        <div className={styles.items}>
          {Object.entries(MARKER_TYPE_SVG_PATHS).map(([type, path]) => (
            <div key={type} className={styles.item}>
              <svg className={styles.iconSvg} viewBox="-10 -10 20 20">
                <circle cx={0} cy={0} r={9} fill="rgba(0,0,0,0.06)" />
                <path d={path} fill="rgba(0,0,0,0.5)" transform="scale(0.7)" />
              </svg>
              <span>{DEVICE_TYPE_LABELS[type] || type}</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};

export default MapLegend;
