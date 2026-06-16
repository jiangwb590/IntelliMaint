import React from 'react';
import { EquipmentMarkerDTO, getHealthColor, MARKER_TYPE_SVG_PATHS } from '@/services/factoryMapApi';
import styles from './EquipmentMarker.module.css';

interface Props {
  marker: EquipmentMarkerDTO;
  viewBoxWidth: number;
  viewBoxHeight: number;
  onClick?: (equipmentId: string) => void;
  onHover?: (marker: EquipmentMarkerDTO | null) => void;
  index?: number;
  isDark?: boolean;
}

const EquipmentMarker: React.FC<Props> = ({
  marker, viewBoxWidth, viewBoxHeight, onClick, onHover, index = 0, isDark = false,
}) => {
  const x = (marker.positionX / 100) * viewBoxWidth;
  const y = (marker.positionY / 100) * viewBoxHeight;
  const size = marker.markerSize || 24;
  const color = getHealthColor(marker.healthScore);
  const svgPath = MARKER_TYPE_SVG_PATHS[marker.markerType] || MARKER_TYPE_SVG_PATHS.GENERIC;

  // 健康弧度仪表参数：270°弧 (从135°到405°，即3/4圈)
  const arcRadius = size + 6;
  const circumference = 2 * Math.PI * arcRadius;
  const arcLength = circumference * 0.75; // 270°
  const healthPct = marker.healthScore != null ? marker.healthScore / 100 : 0;
  const filledLength = arcLength * healthPct;
  const arcOffset = circumference * 0.125; // 从135°开始（顺时针偏移）

  const handleClick = (e: React.MouseEvent) => {
    e.stopPropagation();
    onClick?.(marker.equipmentId);
  };

  const handleMouseEnter = () => {
    onHover?.(marker);
  };

  const handleMouseLeave = () => {
    onHover?.(null);
  };

  // 标签文字截断
  const label = marker.equipmentName.length > 8
    ? marker.equipmentName.slice(0, 7) + '…'
    : marker.equipmentName;
  const labelY = size + 14;
  const labelBgWidth = label.length * 7 + 8;

  return (
    <g
      className={styles.marker}
      style={{ animationDelay: `${index * 60}ms` }}
      transform={`translate(${x}, ${y})${marker.rotation ? ` rotate(${marker.rotation})` : ''}`}
      onClick={handleClick}
      onMouseEnter={handleMouseEnter}
      onMouseLeave={handleMouseLeave}
    >
      <defs>
        <radialGradient id={`grad-${marker.positionId}`}>
          <stop offset="0%" stopColor={color} stopOpacity={1} />
          <stop offset="100%" stopColor={color} stopOpacity={0.75} />
        </radialGradient>
      </defs>

      {/* 告警脉冲动画 */}
      {marker.hasActiveAlert && (
        <circle cx={0} cy={0} r={size + 10} fill={color} opacity={0.3}>
          <animate
            attributeName="r"
            values={`${size + 10};${size + 24};${size + 10}`}
            dur="2s"
            repeatCount="indefinite"
          />
          <animate
            attributeName="opacity"
            values="0.3;0;0.3"
            dur="2s"
            repeatCount="indefinite"
          />
        </circle>
      )}

      {/* 健康弧度轨道（底色） */}
      <circle
        cx={0} cy={0} r={arcRadius}
        fill="none"
        stroke={isDark ? 'rgba(255,255,255,0.1)' : 'rgba(0,0,0,0.08)'}
        strokeWidth={3}
        strokeDasharray={`${arcLength} ${circumference - arcLength}`}
        strokeDashoffset={-arcOffset}
        strokeLinecap="round"
        style={{ pointerEvents: 'none' }}
      />

      {/* 健康弧度填充 */}
      {marker.healthScore != null && (
        <circle
          cx={0} cy={0} r={arcRadius}
          fill="none"
          stroke={color}
          strokeWidth={3}
          strokeDasharray={`${filledLength} ${circumference - filledLength}`}
          strokeDashoffset={-arcOffset}
          strokeLinecap="round"
          className={styles.healthArc}
          style={{ pointerEvents: 'none' }}
        />
      )}

      {/* 中心填充圆（渐变） */}
      <circle
        cx={0} cy={0} r={size}
        fill={`url(#grad-${marker.positionId})`}
        className={styles.innerCircle}
      />

      {/* SVG路径设备图标 */}
      <path
        d={svgPath}
        fill="#fff"
        transform={`scale(${size * 0.06})`}
        style={{ pointerEvents: 'none' }}
      />

      {/* 设备名称标签背景 */}
      <rect
        x={-labelBgWidth / 2}
        y={labelY - 2}
        width={labelBgWidth}
        height={16}
        rx={3}
        fill={isDark ? 'rgba(0,0,0,0.7)' : 'rgba(0,0,0,0.55)'}
        style={{ pointerEvents: 'none' }}
      />

      {/* 设备名称标签 */}
      <text
        x={0}
        y={labelY + 5}
        textAnchor="middle"
        dominantBaseline="central"
        fontSize={11}
        fill="#fff"
        fontFamily="-apple-system, sans-serif"
        style={{ pointerEvents: 'none' }}
      >
        {label}
      </text>
    </g>
  );
};

export default EquipmentMarker;
