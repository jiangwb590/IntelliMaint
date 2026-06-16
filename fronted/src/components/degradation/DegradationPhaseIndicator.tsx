import React from 'react';
import { Tag } from 'antd';
import {
  DegradationPhase, DEGRADATION_PHASE_LABELS,
  DEGRADATION_PHASE_COLORS
} from '@/services/degradationApi';
import styles from './DegradationPhaseIndicator.module.css';

interface DegradationPhaseIndicatorProps {
  currentPhase: DegradationPhase;
  healthScore: number | null;
  degradationRate: number | null;
  remainingUsefulLifeHours: number | null;
}

const PHASES: DegradationPhase[] = [
  'NORMAL', 'MILD_DEGRADATION', 'MODERATE_DEGRADATION',
  'SEVERE_DEGRADATION', 'FAULT',
];

const SCORE_RANGES: Record<string, string> = {
  NORMAL: '85-100',
  MILD_DEGRADATION: '68-84',
  MODERATE_DEGRADATION: '48-67',
  SEVERE_DEGRADATION: '25-47',
  FAULT: '0-24',
};

const DegradationPhaseIndicator: React.FC<DegradationPhaseIndicatorProps> = ({
  currentPhase, healthScore, degradationRate, remainingUsefulLifeHours
}) => {
  const currentIdx = PHASES.indexOf(currentPhase);

  const formatRate = (rate: number | null) => {
    if (rate == null) return '-';
    const val = rate.toFixed(2);
    return rate < 0 ? `${val} 分/天` : `+${val} 分/天`;
  };

  const formatRUL = (hours: number | null) => {
    if (hours == null) return '-';
    if (hours >= 8760) return `${Math.round(hours / 8760)} 年+`;
    if (hours >= 720) return `${Math.round(hours / 720)} 月`;
    if (hours >= 24) return `${Math.round(hours / 24)} 天`;
    return `${hours} 小时`;
  };

  return (
    <div>
      <div className={styles.indicator}>
        {PHASES.map((phase, idx) => {
          const isActive = idx === currentIdx;
          const color = DEGRADATION_PHASE_COLORS[phase];
          return (
            <div
              key={phase}
              className={`${styles.phaseStep} ${isActive ? styles.active : ''}`}
              style={{
                borderLeft: idx === 0 ? `3px solid ${color}` : undefined,
                borderRight: `3px solid ${color}`,
                background: isActive ? `${color}15` : undefined,
              }}
            >
              <div className={styles.phaseLabel} style={{ color: isActive ? color : undefined }}>
                {DEGRADATION_PHASE_LABELS[phase]}
              </div>
              <div className={styles.phaseScore}>{SCORE_RANGES[phase]}</div>
              {isActive && (
                <div className={styles.phaseMarker} style={{ color }} />
              )}
            </div>
          );
        })}
      </div>
      <div className={styles.phaseInfo}>
        <div className={styles.phaseInfoItem}>
          <span>健康分数:</span>
          <span className={styles.phaseInfoValue}>{healthScore ?? '-'}</span>
        </div>
        <div className={styles.phaseInfoItem}>
          <span>退化速率:</span>
          <span className={styles.phaseInfoValue} style={{ color: (degradationRate ?? 0) < 0 ? '#ef4444' : '#10b981' }}>
            {formatRate(degradationRate)}
          </span>
        </div>
        <div className={styles.phaseInfoItem}>
          <span>预估RUL:</span>
          <span className={styles.phaseInfoValue}>{formatRUL(remainingUsefulLifeHours)}</span>
        </div>
        <div className={styles.phaseInfoItem}>
          <Tag color={DEGRADATION_PHASE_COLORS[currentPhase]}>
            {DEGRADATION_PHASE_LABELS[currentPhase]}
          </Tag>
        </div>
      </div>
    </div>
  );
};

export default DegradationPhaseIndicator;
