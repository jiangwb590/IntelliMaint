import React, { useCallback, useEffect, useRef, useState } from 'react';
import { ZoomInOutlined, ZoomOutOutlined, ReloadOutlined, EditOutlined, CloudUploadOutlined } from '@ant-design/icons';
import { FactoryMapViewDTO, EquipmentMarkerDTO, getHealthColor, HEALTH_COLORS } from '@/services/factoryMapApi';
import EquipmentMarker from './EquipmentMarker';
import styles from './WorkshopMapSVG.module.css';

interface Props {
  viewData: FactoryMapViewDTO;
  onMarkerClick?: (equipmentId: string) => void;
  editMode?: boolean;
  onPositionChange?: (positionId: string, x: number, y: number) => void;
}

/** 按区域分组，计算包围盒 */
interface ZoneRect {
  label: string;
  x: number;
  y: number;
  width: number;
  height: number;
  dominantHealth: 'healthy' | 'warning' | 'critical' | 'unknown';
  healthyCount: number;
  warningCount: number;
  criticalCount: number;
  totalCount: number;
}

function computeZones(
  markers: EquipmentMarkerDTO[],
  vw: number,
  vh: number,
): ZoneRect[] {
  const groups = new Map<string, EquipmentMarkerDTO[]>();
  markers.forEach(m => {
    const key = m.zoneLabel || '默认';
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key)!.push(m);
  });

  const zones: ZoneRect[] = [];
  groups.forEach((items, label) => {
    const xs = items.map(m => (m.positionX / 100) * vw);
    const ys = items.map(m => (m.positionY / 100) * vh);
    const pad = 40;
    const x1 = Math.max(0, Math.min(...xs) - pad);
    const y1 = Math.max(0, Math.min(...ys) - pad);
    const x2 = Math.min(vw, Math.max(...xs) + pad);
    const y2 = Math.min(vh, Math.max(...ys) + pad);

    let healthy = 0, warning = 0, critical = 0;
    items.forEach(m => {
      if (m.healthScore == null) critical++;
      else if (m.healthScore >= 80) healthy++;
      else if (m.healthScore >= 60) warning++;
      else critical++;
    });

    let dominant: ZoneRect['dominantHealth'] = 'unknown';
    if (critical > 0) dominant = 'critical';
    else if (warning > 0) dominant = 'warning';
    else if (healthy > 0) dominant = 'healthy';

    zones.push({ label, x: x1, y: y1, width: x2 - x1, height: y2 - y1, dominantHealth: dominant, healthyCount: healthy, warningCount: warning, criticalCount: critical, totalCount: items.length });
  });
  return zones;
}

const WorkshopMapSVG: React.FC<Props> = ({
  viewData,
  onMarkerClick,
  editMode = false,
  onPositionChange,
}) => {
  const svgRef = useRef<SVGSVGElement>(null);
  const containerRef = useRef<HTMLDivElement>(null);
  const [hoveredMarker, setHoveredMarker] = useState<EquipmentMarkerDTO | null>(null);
  const [dragging, setDragging] = useState<{ positionId: string; offsetX: number; offsetY: number } | null>(null);
  const [zoom, setZoom] = useState(1);
  const [tooltipPos, setTooltipPos] = useState({ x: 0, y: 0 });
  const [isDark, setIsDark] = useState(false);

  const viewBoxWidth = viewData.floorPlanWidth || 1200;
  const viewBoxHeight = viewData.floorPlanHeight || 800;

  // 检测暗色模式
  useEffect(() => {
    const check = () => setIsDark(document.documentElement.dataset.theme === 'dark');
    check();
    const observer = new MutationObserver(check);
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
    return () => observer.disconnect();
  }, []);

  // 区域数据
  const zones = computeZones(viewData.equipmentMarkers, viewBoxWidth, viewBoxHeight);

  const handleSvgClick = useCallback((e: React.MouseEvent<SVGSVGElement>) => {
    if (!editMode || !svgRef.current || dragging) return;
  }, [editMode, dragging]);

  const handleMouseDown = useCallback((e: React.MouseEvent, marker: EquipmentMarkerDTO) => {
    if (!editMode || !svgRef.current) return;
    e.stopPropagation();
    const svg = svgRef.current;
    const rect = svg.getBoundingClientRect();
    const svgX = ((e.clientX - rect.left) / rect.width) * viewBoxWidth;
    const svgY = ((e.clientY - rect.top) / rect.height) * viewBoxHeight;
    const markerX = (marker.positionX / 100) * viewBoxWidth;
    const markerY = (marker.positionY / 100) * viewBoxHeight;
    setDragging({ positionId: marker.positionId, offsetX: svgX - markerX, offsetY: svgY - markerY });
  }, [editMode, viewBoxWidth, viewBoxHeight]);

  const handleSvgMouseMove = useCallback((e: React.MouseEvent<SVGSVGElement>) => {
    if (!dragging || !svgRef.current) return;
    const svg = svgRef.current;
    const rect = svg.getBoundingClientRect();
    const svgX = ((e.clientX - rect.left) / rect.width) * viewBoxWidth;
    const svgY = ((e.clientY - rect.top) / rect.height) * viewBoxHeight;
    const newX = ((svgX - dragging.offsetX) / viewBoxWidth) * 100;
    const newY = ((svgY - dragging.offsetY) / viewBoxHeight) * 100;
    onPositionChange?.(dragging.positionId, Math.max(0, Math.min(100, newX)), Math.max(0, Math.min(100, newY)));
  }, [dragging, viewBoxWidth, viewBoxHeight, onPositionChange]);

  const handleMouseUp = useCallback(() => setDragging(null), []);

  // 跟随光标
  const handleContainerMouseMove = useCallback((e: React.MouseEvent) => {
    if (!containerRef.current) return;
    const rect = containerRef.current.getBoundingClientRect();
    setTooltipPos({ x: e.clientX - rect.left, y: e.clientY - rect.top });
  }, []);

  const zoomIn = () => setZoom(z => Math.min(z + 0.2, 3));
  const zoomOut = () => setZoom(z => Math.max(z - 0.2, 0.5));
  const zoomReset = () => { setZoom(1); };

  // 空状态 SVG
  const emptyFloorPlan = `
    <defs>
      <pattern id="grid" width="40" height="40" patternUnits="userSpaceOnUse">
        <circle cx="20" cy="20" r="1" fill="rgba(0,0,0,0.06)"/>
      </pattern>
    </defs>
    <rect x="0" y="0" width="${viewBoxWidth}" height="${viewBoxHeight}" rx="8" fill="#fafbfc" stroke="#d9d9d9" stroke-width="2" stroke-dasharray="8,4"/>
    <rect x="0" y="0" width="${viewBoxWidth}" height="${viewBoxHeight}" fill="url(#grid)"/>
  `;

  // 区域颜色和透明度映射
  const zoneOpacity: Record<string, number> = { healthy: 0.06, warning: 0.10, critical: 0.15, unknown: 0.04 };
  const zoneHoverOpacity: Record<string, number> = { healthy: 0.15, warning: 0.20, critical: 0.25, unknown: 0.10 };

  // tooltip 边界夹紧
  const getTooltipStyle = (): React.CSSProperties => {
    if (!hoveredMarker) return { display: 'none' };
    const containerW = containerRef.current?.clientWidth || 800;
    const containerH = containerRef.current?.clientHeight || 600;
    const tw = 200, th = 140;
    let left = tooltipPos.x + 16;
    let top = tooltipPos.y - 8;
    if (left + tw > containerW) left = tooltipPos.x - tw - 16;
    if (top + th > containerH) top = containerH - th - 8;
    if (top < 8) top = 8;
    return { left, top, display: 'block' };
  };

  const healthColor = hoveredMarker ? getHealthColor(hoveredMarker.healthScore) : HEALTH_COLORS.unknown;

  return (
    <div
      className={styles.container}
      ref={containerRef}
      onMouseMove={handleContainerMouseMove}
    >
      {/* 缩放控件 - 垂直胶囊 */}
      <div className={styles.zoomControls}>
        <button className={styles.zoomBtn} onClick={zoomIn} title="放大">
          <ZoomInOutlined />
        </button>
        <span className={styles.zoomLabel}>{Math.round(zoom * 100)}%</span>
        <button className={styles.zoomBtn} onClick={zoomOut} title="缩小">
          <ZoomOutOutlined />
        </button>
        <button className={styles.zoomBtn} onClick={zoomReset} title="重置">
          <ReloadOutlined />
        </button>
      </div>

      <div className={styles.svgWrapper}>
        <svg
          ref={svgRef}
          viewBox={`0 0 ${viewBoxWidth} ${viewBoxHeight}`}
          className={styles.svg}
          style={{ transform: `scale(${zoom})` }}
          onClick={handleSvgClick}
          onMouseMove={editMode ? handleSvgMouseMove : undefined}
          onMouseUp={editMode ? handleMouseUp : undefined}
          onMouseLeave={editMode ? handleMouseUp : undefined}
        >
          {/* 背景平面图层 */}
          <g dangerouslySetInnerHTML={{ __html: viewData.floorPlanSvg || emptyFloorPlan }} />

          {/* 区域高亮层 */}
          <g className={styles.zoneLayer}>
            {zones.map((zone, i) => (
              <g key={i}>
                <rect
                  x={zone.x} y={zone.y}
                  width={zone.width} height={zone.height}
                  rx={12}
                  fill={HEALTH_COLORS[zone.dominantHealth]}
                  opacity={zoneOpacity[zone.dominantHealth]}
                  className={styles.zoneRect}
                  data-hover-opacity={zoneHoverOpacity[zone.dominantHealth]}
                />
                {/* 区域名称标签 */}
                <text
                  x={zone.x + 12}
                  y={zone.y + 18}
                  fontSize={13}
                  fill={isDark ? 'rgba(255,255,255,0.5)' : 'rgba(0,0,0,0.35)'}
                  fontWeight={600}
                  style={{ pointerEvents: 'none' }}
                >
                  {zone.label}
                </text>
                {/* 区域健康摘要 */}
                <g transform={`translate(${zone.x + zone.width - 80}, ${zone.y + 10})`}>
                  <rect width={72} height={18} rx={9} fill={isDark ? 'rgba(0,0,0,0.4)' : 'rgba(255,255,255,0.85)'} style={{ pointerEvents: 'none' }} />
                  <text x={8} y={13} fontSize={10} fill={HEALTH_COLORS.healthy} style={{ pointerEvents: 'none' }}>{zone.healthyCount}</text>
                  <text x={24} y={13} fontSize={10} fill={HEALTH_COLORS.warning} style={{ pointerEvents: 'none' }}>{zone.warningCount}</text>
                  <text x={40} y={13} fontSize={10} fill={HEALTH_COLORS.critical} style={{ pointerEvents: 'none' }}>{zone.criticalCount}</text>
                  <text x={54} y={13} fontSize={9} fill={isDark ? 'rgba(255,255,255,0.4)' : 'rgba(0,0,0,0.35)'} style={{ pointerEvents: 'none' }}>台</text>
                </g>
              </g>
            ))}
          </g>

          {/* 设备标记层 */}
          <g className={styles.markerLayer}>
            {viewData.equipmentMarkers.map((marker, idx) => (
              <g key={marker.positionId} onMouseDown={editMode ? (e) => handleMouseDown(e, marker) : undefined}>
                <EquipmentMarker
                  marker={marker}
                  viewBoxWidth={viewBoxWidth}
                  viewBoxHeight={viewBoxHeight}
                  onClick={editMode ? undefined : onMarkerClick}
                  onHover={setHoveredMarker}
                  index={idx}
                  isDark={isDark}
                />
              </g>
            ))}
          </g>
        </svg>

        {/* 空状态提示 */}
        {!viewData.floorPlanSvg && (
          <div className={styles.emptyOverlay}>
            <CloudUploadOutlined className={styles.emptyIcon} />
            <div className={styles.emptyText}>上传车间平面图</div>
            <div className={styles.emptySubtext}>在编辑模式下添加设备到地图</div>
          </div>
        )}
      </div>

      {/* 跟随光标的信息面板 */}
      {hoveredMarker && !editMode && (
        <div className={styles.tooltip} style={{ ...getTooltipStyle(), borderLeftColor: healthColor }}>
          <div className={styles.tooltipTitle}>{hoveredMarker.equipmentName}</div>
          <div className={styles.tooltipRow}>
            <span>编码</span>
            <span className={styles.tooltipValue}>{hoveredMarker.equipmentCode}</span>
          </div>
          <div className={styles.tooltipRow}>
            <span>健康度</span>
            <span className={styles.tooltipValue} style={{ color: healthColor, fontWeight: 600 }}>
              {hoveredMarker.healthScore != null ? `${hoveredMarker.healthScore}分` : '无数据'}
            </span>
          </div>
          {/* 健康条 */}
          <div className={styles.healthBar}>
            <div
              className={styles.healthBarFill}
              style={{ width: `${hoveredMarker.healthScore ?? 0}%`, background: healthColor }}
            />
          </div>
          {hoveredMarker.zoneLabel && (
            <div className={styles.tooltipRow}>
              <span>区域</span>
              <span className={styles.tooltipValue}>{hoveredMarker.zoneLabel}</span>
            </div>
          )}
          <div className={styles.tooltipHint}>点击查看详情</div>
        </div>
      )}

      {editMode && (
        <div className={styles.editHint}>
          <EditOutlined style={{ marginRight: 6 }} />
          编辑模式：拖拽设备标记调整位置
        </div>
      )}
    </div>
  );
};

export default WorkshopMapSVG;
