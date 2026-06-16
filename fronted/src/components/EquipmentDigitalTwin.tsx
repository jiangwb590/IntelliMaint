import React, { useState, useMemo } from 'react';
import { Tag, Spin } from 'antd';
import { digitalTwinApi, TwinViewData, SensorReadingWithPosition } from '../services/digitalTwinApi';
import styles from './EquipmentDigitalTwin.module.css';

interface Props {
  equipmentId: string;
  equipmentName?: string;
}

/** 传感器类型 -> 图标和颜色 */
const SENSOR_TYPE_MAP: Record<string, { icon: string; color: string }> = {
  TEMPERATURE: { icon: '🌡', color: '#ef4444' },
  PRESSURE:    { icon: '⚡', color: '#6366f1' },
  VIBRATION:   { icon: '〰', color: '#f59e0b' },
  VOLTAGE:     { icon: '🔌', color: '#10b981' },
  CURRENT:     { icon: '∓', color: '#8b5cf6' },
  SPEED:       { icon: '⟳', color: '#06b6d4' },
  FLOW:        { icon: '≋', color: '#3b82f6' },
  LEVEL:       { icon: '☰', color: '#14b8a6' },
  CUSTOM:      { icon: '◉', color: '#64748b' },
};

/** 根据传感器状态获取热力颜色 */
function getHeatColor(sensor: SensorReadingWithPosition): string {
  if (sensor.isAbnormal) return '#ff4d4f';
  const value = sensor.value;
  const min = sensor.thresholdMin;
  const max = sensor.thresholdMax;
  if (value == null || min == null || max == null) return '#52c41a';
  const range = max - min;
  if (range <= 0) return '#52c41a';
  const ratio = (value - min) / range;
  if (ratio > 0.9 || ratio < 0.1) return '#faad14';
  return '#52c41a';
}

function getZoneFill(zoneStatus: string, base: string): string {
  if (zoneStatus === 'CRITICAL') return '#fecaca';
  if (zoneStatus === 'WARNING') return '#fde68a';
  return base;
}

type EquipmentType = 'cnc' | 'pump' | 'generic';

function detectEquipmentType(name: string): EquipmentType {
  const n = name.toLowerCase();
  if (n.includes('数控') || n.includes('cnc') || n.includes('机床') || n.includes('加工中心')) return 'cnc';
  if (n.includes('泵') || n.includes('pump') || n.includes('压缩机') || n.includes('风机') || n.includes('fan')) return 'pump';
  return 'generic';
}

// ==================== 离心泵2D结构图 ====================
function CentrifugalPumpStructure({ zones }: { zones: { zoneName: string; status: string }[] }) {
  const zs: Record<string, string> = {};
  zones.forEach(z => { zs[z.zoneName] = z.status; });

  return (
    <g>
      {/* ===== 底座/基座 ===== */}
      <rect x="60" y="370" width="680" height="50" rx="4" fill={getZoneFill(zs['底座'], '#e2e8f0')} stroke="#94a3b8" strokeWidth="1.5" />
      <text x="400" y="400" textAnchor="middle" fontSize="12" fill="#475569" fontWeight="600">底座 Base Plate</text>

      {/* ===== 驱动电机（左侧） ===== */}
      <rect x="60" y="100" width="200" height="270" rx="10" fill={getZoneFill(zs['电机'], '#dcfce7')} stroke="#4ade80" strokeWidth="2" />
      {/* 电机外壳轮廓 */}
      <rect x="80" y="120" width="160" height="230" rx="8" fill="#f0fdf4" stroke="#22c55e" strokeWidth="1" />
      {/* 散热片 */}
      {[0,1,2,3,4,5,6,7,8].map(i => (
        <rect key={i} x="85" y={130 + i * 24} width="30" height="18" rx="2" fill="#bbf7d0" stroke="#86efac" strokeWidth="0.5" />
      ))}
      {/* 风扇端盖 */}
      <circle cx="120" cy="200" r="35" fill="#d1fae5" stroke="#16a34a" strokeWidth="1.5" />
      <text x="120" y="195" textAnchor="middle" fontSize="9" fill="#166534">风扇</text>
      <text x="120" y="210" textAnchor="middle" fontSize="8" fill="#166534">Fan</text>
      {/* 接线盒 */}
      <rect x="190" y="140" width="50" height="50" rx="4" fill="#a7f3d0" stroke="#059669" strokeWidth="1" />
      <text x="215" y="170" textAnchor="middle" fontSize="8" fill="#065f46">接线盒</text>
      {/* 铭牌 */}
      <rect x="175" y="250" width="55" height="30" rx="3" fill="#6ee7b7" stroke="#10b981" strokeWidth="1" />
      <text x="202" y="265" textAnchor="middle" fontSize="7" fill="#065f46">铭牌</text>
      <text x="202" y="275" textAnchor="middle" fontSize="7" fill="#065f46">Nameplate</text>
      <text x="160" y="330" textAnchor="middle" fontSize="13" fill="#166534" fontWeight="700">驱动电机 Motor</text>

      {/* ===== 联轴器（电机和泵之间） ===== */}
      <rect x="260" y="200" width="60" height="50" rx="6" fill={getZoneFill(zs['联轴器'], '#fef3c7')} stroke="#f59e0b" strokeWidth="1.5" />
      <circle cx="280" cy="225" r="12" fill="#fde68a" stroke="#d97706" strokeWidth="1.5" />
      <circle cx="300" cy="225" r="12" fill="#fde68a" stroke="#d97706" strokeWidth="1.5" />
      <text x="290" y="245" textAnchor="middle" fontSize="9" fill="#854d0e" fontWeight="600">联轴器 Coupling</text>

      {/* ===== 泵壳体（蜗壳） ===== */}
      <path
        d="M320,130 L320,340 Q320,360 340,360 L560,360 Q600,360 600,320 L600,150 Q600,110 560,110 L340,110 Q320,110 320,130 Z"
        fill={getZoneFill(zs['泵体'], '#dbeafe')}
        stroke="#3b82f6"
        strokeWidth="2"
      />
      {/* 蜗壳内部轮廓 */}
      <ellipse cx="460" cy="235" rx="110" ry="95" fill="#eff6ff" stroke="#93c5fd" strokeWidth="1" />
      {/* 叶轮 */}
      <circle cx="460" cy="235" r="60" fill="#bfdbfe" stroke="#2563eb" strokeWidth="2" />
      {/* 叶轮流道 */}
      {[0,45,90,135,180,225,270,315].map(angle => (
        <line
          key={angle}
          x1={460 + 10 * Math.cos(angle * Math.PI / 180)}
          y1={235 + 10 * Math.sin(angle * Math.PI / 180)}
          x2={460 + 55 * Math.cos(angle * Math.PI / 180)}
          y2={235 + 55 * Math.sin(angle * Math.PI / 180)}
          stroke="#60a5fa"
          strokeWidth="3"
          strokeLinecap="round"
        />
      ))}
      {/* 中心轴孔 */}
      <circle cx="460" cy="235" r="10" fill="#2563eb" stroke="#1d4ed8" strokeWidth="1" />
      <text x="460" y="238" textAnchor="middle" fontSize="7" fill="white" fontWeight="bold">轴</text>
      <text x="460" y="310" textAnchor="middle" fontSize="13" fill="#1e40af" fontWeight="700">泵体 Pump Casing</text>
      <text x="460" y="327" textAnchor="middle" fontSize="10" fill="#3b82f6">（蜗壳+叶轮）</text>

      {/* ===== 进口管路（左侧下方） ===== */}
      <rect x="320" y="240" width="-40" height="60" rx="0" fill="none" />
      <path
        d="M320,260 L200,260 L200,340 L160,340"
        fill="none"
        stroke="#64748b"
        strokeWidth="8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M320,280 L220,280 L220,340 L160,340"
        fill="none"
        stroke="#94a3b8"
        strokeWidth="8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      {/* 进口法兰 */}
      <rect x="140" y="330" width="40" height="30" rx="3" fill={getZoneFill(zs['进口管路'], '#f1f5f9')} stroke="#64748b" strokeWidth="1.5" />
      <text x="115" y="350" textAnchor="middle" fontSize="9" fill="#475569" fontWeight="600">进口</text>
      <text x="115" y="362" textAnchor="middle" fontSize="8" fill="#64748b">Inlet</text>
      {/* 进口箭头 */}
      <polygon points="160,345 175,345 167,355" fill="#3b82f6" />

      {/* ===== 出口管路（顶部向上） ===== */}
      <path
        d="M460,110 L460,55"
        fill="none"
        stroke="#64748b"
        strokeWidth="10"
        strokeLinecap="round"
      />
      <path
        d="M450,110 L450,55"
        fill="none"
        stroke="#94a3b8"
        strokeWidth="10"
        strokeLinecap="round"
      />
      {/* 出口法兰 */}
      <rect x="440" y="38" width="40" height="25" rx="3" fill={getZoneFill(zs['出口管路'], '#f1f5f9')} stroke="#64748b" strokeWidth="1.5" />
      <text x="460" y="30" textAnchor="middle" fontSize="9" fill="#475569" fontWeight="600">出口</text>
      <text x="460" y="20" textAnchor="middle" fontSize="8" fill="#64748b">Outlet</text>
      {/* 出口箭头 */}
      <polygon points="455,42 465,42 460,32" fill="#3b82f6" />

      {/* ===== 机械密封（泵轴入口处） ===== */}
      <rect x="310" y="205" width="20" height="40" rx="3" fill={getZoneFill(zs['密封'], '#fce7f3')} stroke="#ec4899" strokeWidth="1.5" />
      <text x="300" y="230" textAnchor="end" fontSize="8" fill="#9d174d" fontWeight="600">机械密封</text>
      <text x="300" y="240" textAnchor="end" fontSize="7" fill="#be185d">Seal</text>

      {/* ===== 轴承箱（联轴器侧） ===== */}
      <rect x="310" y="310" width="60" height="35" rx="4" fill={getZoneFill(zs['轴承'], '#fef9c3')} stroke="#eab308" strokeWidth="1.5" />
      <text x="340" y="332" textAnchor="middle" fontSize="8" fill="#854d0e" fontWeight="600">轴承 Bearing</text>

      {/* ===== 排液管（底部） ===== */}
      <path d="M480,360 L480,395 L540,395" fill="none" stroke="#94a3b8" strokeWidth="4" strokeLinecap="round" />
      <circle cx="540" cy="395" r="5" fill="#94a3b8" />
      <text x="520" y="412" textAnchor="middle" fontSize="7" fill="#64748b">排液口 Drain</text>

      {/* ===== 流向箭头（泵内） ===== */}
      <path d="M380,235 Q380,180 460,175" fill="none" stroke="#93c5fd" strokeWidth="1.5" strokeDasharray="4,3" markerEnd="url(#arrowBlue)" />
      <path d="M460,295 Q540,290 540,235" fill="none" stroke="#93c5fd" strokeWidth="1.5" strokeDasharray="4,3" markerEnd="url(#arrowBlue)" />
      <defs>
        <marker id="arrowBlue" markerWidth="8" markerHeight="6" refX="8" refY="3" orient="auto">
          <polygon points="0,0 8,3 0,6" fill="#3b82f6" />
        </marker>
      </defs>
    </g>
  );
}

// ==================== CNC 数控机床2D结构图 ====================
function CncMachineStructure({ zones }: { zones: { zoneName: string; status: string }[] }) {
  const zs: Record<string, string> = {};
  zones.forEach(z => { zs[z.zoneName] = z.status; });

  return (
    <g>
      {/* 底座 */}
      <rect x="40" y="360" width="720" height="60" rx="4" fill={getZoneFill(zs['底座'], '#e2e8f0')} stroke="#94a3b8" strokeWidth="1.5" />
      <text x="400" y="395" textAnchor="middle" fontSize="13" fill="#475569" fontWeight="600">底座 Bed</text>
      {/* 工作台 */}
      <rect x="180" y="290" width="300" height="70" rx="3" fill={getZoneFill(zs['工作台'], '#dbeafe')} stroke="#60a5fa" strokeWidth="1.5" />
      <text x="330" y="330" textAnchor="middle" fontSize="12" fill="#1e40af" fontWeight="600">工作台 Table</text>
      <rect x="260" y="298" width="80" height="40" rx="2" fill="#bfdbfe" stroke="#93c5fd" strokeWidth="1" />
      <text x="300" y="323" textAnchor="middle" fontSize="9" fill="#3b82f6">工件</text>
      {/* 立柱 */}
      <rect x="60" y="70" width="80" height="290" rx="4" fill={getZoneFill(zs['主轴'], '#f1f5f9')} stroke="#94a3b8" strokeWidth="1.5" />
      <text x="100" y="220" textAnchor="middle" fontSize="11" fill="#475569" fontWeight="600" writingMode="tb">立柱 Column</text>
      {/* 主轴箱 */}
      <rect x="140" y="80" width="160" height="90" rx="6" fill={getZoneFill(zs['主轴'], '#fef3c7')} stroke="#f59e0b" strokeWidth="2" />
      <text x="220" y="130" textAnchor="middle" fontSize="13" fill="#92400e" fontWeight="700">主轴箱 Spindle</text>
      {/* 主轴 */}
      <rect x="200" y="170" width="40" height="120" rx="3" fill={getZoneFill(zs['主轴'], '#fef9c3')} stroke="#eab308" strokeWidth="1.5" />
      <text x="220" y="240" textAnchor="middle" fontSize="10" fill="#854d0e" fontWeight="600">主轴</text>
      <polygon points="210,290 230,290 220,310" fill="#fbbf24" stroke="#d97706" strokeWidth="1" />
      {/* 电机 */}
      <rect x="310" y="85" width="100" height="70" rx="8" fill={getZoneFill(zs['电机'], '#dcfce7')} stroke="#4ade80" strokeWidth="1.5" />
      <circle cx="340" cy="120" r="20" fill="#bbf7d0" stroke="#22c55e" strokeWidth="1.5" />
      <text x="340" y="125" textAnchor="middle" fontSize="10" fill="#166534" fontWeight="bold">M</text>
      <text x="375" y="125" textAnchor="middle" fontSize="11" fill="#166534" fontWeight="600">电机</text>
      <line x1="310" y1="110" x2="300" y2="110" stroke="#86efac" strokeWidth="3" strokeDasharray="6,3" />
      {/* 液压系统 */}
      <rect x="520" y="80" width="180" height="100" rx="6" fill={getZoneFill(zs['液压系统'], '#ede9fe')} stroke="#a78bfa" strokeWidth="1.5" />
      <text x="610" y="118" textAnchor="middle" fontSize="12" fill="#5b21b6" fontWeight="700">液压系统 Hydraulic</text>
      <circle cx="560" cy="145" r="18" fill="#ddd6fe" stroke="#8b5cf6" strokeWidth="1.5" />
      <text x="560" y="149" textAnchor="middle" fontSize="9" fill="#6d28d9" fontWeight="bold">泵</text>
      <rect x="600" y="130" width="60" height="35" rx="4" fill="#ddd6fe" stroke="#8b5cf6" strokeWidth="1" />
      <text x="630" y="152" textAnchor="middle" fontSize="9" fill="#6d28d9">油箱</text>
      <path d="M560,127 L560,100 L510,100 L510,125" fill="none" stroke="#a78bfa" strokeWidth="2" />
      {/* 控制柜 */}
      <rect x="520" y="200" width="180" height="160" rx="6" fill={getZoneFill(zs['控制柜'], '#f0f9ff')} stroke="#38bdf8" strokeWidth="1.5" />
      <text x="610" y="230" textAnchor="middle" fontSize="12" fill="#0c4a6e" fontWeight="700">控制柜 CNC Ctrl</text>
      <rect x="545" y="245" width="80" height="50" rx="4" fill="#bae6fd" stroke="#0ea5e9" strokeWidth="1.5" />
      <text x="585" y="275" textAnchor="middle" fontSize="10" fill="#0369a1" fontWeight="bold">CNC</text>
      <circle cx="555" cy="315" r="8" fill="#4ade80" stroke="#16a34a" strokeWidth="1" />
      <circle cx="580" cy="315" r="8" fill="#fbbf24" stroke="#ca8a04" strokeWidth="1" />
      <circle cx="605" cy="315" r="8" fill="#f87171" stroke="#dc2626" strokeWidth="1" />
      <rect x="640" y="255" width="45" height="80" rx="3" fill="#e0f2fe" stroke="#38bdf8" strokeWidth="1" />
      <text x="662" y="300" textAnchor="middle" fontSize="8" fill="#0284c7">驱动器</text>
      {/* 冷却系统 */}
      <rect x="520" y="360" width="120" height="60" rx="4" fill={getZoneFill(zs['冷却系统'], '#ecfdf5')} stroke="#6ee7b7" strokeWidth="1.5" />
      <text x="580" y="395" textAnchor="middle" fontSize="11" fill="#065f46" fontWeight="600">冷却系统 Coolant</text>
      <path d="M520,380 L490,380 L490,200 L310,200" fill="none" stroke="#6ee7b7" strokeWidth="1.5" strokeDasharray="4,3" />
      {/* 排屑器 */}
      <rect x="60" y="360" width="120" height="60" rx="4" fill={getZoneFill(zs['排屑器'], '#f8fafc')} stroke="#94a3b8" strokeWidth="1" />
      <text x="120" y="395" textAnchor="middle" fontSize="11" fill="#475569" fontWeight="600">排屑器</text>
      {/* 电气连接 */}
      <path d="M520,280 L490,280 L490,170 L410,170" fill="none" stroke="#94a3b8" strokeWidth="1" strokeDasharray="4,3" />
    </g>
  );
}

// ==================== 通用工业设备结构图 ====================
function GenericEquipmentStructure({ zones, equipmentName }: { zones: { zoneName: string; status: string }[]; equipmentName: string }) {
  const zs: Record<string, string> = {};
  zones.forEach(z => { zs[z.zoneName] = z.status; });

  return (
    <g>
      {/* 设备外壳 */}
      <rect x="100" y="60" width="600" height="330" rx="12" fill="#f8fafc" stroke="#cbd5e1" strokeWidth="2" />
      <text x="400" y="90" textAnchor="middle" fontSize="14" fill="#334155" fontWeight="600">{equipmentName || '工业设备'}</text>

      {/* 驱动单元（左上） */}
      <rect x="120" y="110" width="180" height="120" rx="8" fill={getZoneFill(zs['驱动'], '#dcfce7')} stroke="#4ade80" strokeWidth="1.5" />
      <circle cx="200" cy="165" r="30" fill="#bbf7d0" stroke="#22c55e" strokeWidth="2" />
      <text x="200" y="170" textAnchor="middle" fontSize="14" fill="#166534" fontWeight="bold">M</text>
      <text x="210" y="215" textAnchor="middle" fontSize="11" fill="#166534" fontWeight="600">驱动单元</text>

      {/* 传动轴（连接） */}
      <line x1="300" y1="170" x2="380" y2="170" stroke="#94a3b8" strokeWidth="6" strokeLinecap="round" />
      <rect x="310" y="155" width="60" height="30" rx="4" fill={getZoneFill(zs['传动'], '#fef3c7')} stroke="#f59e0b" strokeWidth="1" />
      <text x="340" y="174" textAnchor="middle" fontSize="8" fill="#854d0e">传动</text>

      {/* 工作单元（中间） */}
      <rect x="380" y="110" width="200" height="120" rx="8" fill={getZoneFill(zs['工作'], '#dbeafe')} stroke="#3b82f6" strokeWidth="1.5" />
      <circle cx="480" cy="165" r="35" fill="#bfdbfe" stroke="#2563eb" strokeWidth="2" />
      <circle cx="480" cy="165" r="15" fill="#93c5fd" stroke="#1d4ed8" strokeWidth="1.5" />
      <text x="480" y="215" textAnchor="middle" fontSize="11" fill="#1e40af" fontWeight="600">工作单元</text>

      {/* 进口（左下） */}
      <path d="M60,300 L120,300 L120,280" fill="none" stroke="#64748b" strokeWidth="6" strokeLinecap="round" strokeLinejoin="round" />
      <polygon points="70,295 70,305 55,300" fill="#3b82f6" />
      <text x="70" y="280" textAnchor="middle" fontSize="9" fill="#475569" fontWeight="600">进口</text>

      {/* 出口（右上） */}
      <path d="M580,150 L660,150 L700,150" fill="none" stroke="#64748b" strokeWidth="6" strokeLinecap="round" strokeLinejoin="round" />
      <polygon points="690,145 690,155 705,150" fill="#3b82f6" />
      <text x="700" y="140" textAnchor="middle" fontSize="9" fill="#475569" fontWeight="600">出口</text>

      {/* 控制单元（右下） */}
      <rect x="420" y="260" width="260" height="110" rx="8" fill={getZoneFill(zs['控制'], '#f0f9ff')} stroke="#38bdf8" strokeWidth="1.5" />
      <rect x="445" y="278" width="70" height="40" rx="4" fill="#bae6fd" stroke="#0ea5e9" strokeWidth="1" />
      <text x="480" y="303" textAnchor="middle" fontSize="9" fill="#0369a1" fontWeight="bold">PLC</text>
      <circle cx="545" cy="298" r="8" fill="#4ade80" stroke="#16a34a" strokeWidth="1" />
      <circle cx="570" cy="298" r="8" fill="#fbbf24" stroke="#ca8a04" strokeWidth="1" />
      <circle cx="595" cy="298" r="8" fill="#f87171" stroke="#dc2626" strokeWidth="1" />
      <text x="550" y="340" textAnchor="middle" fontSize="11" fill="#0c4a6e" fontWeight="600">控制单元 Control</text>

      {/* 底座 */}
      <rect x="100" y="390" width="600" height="30" rx="4" fill="#e2e8f0" stroke="#94a3b8" strokeWidth="1" />
      <text x="400" y="410" textAnchor="middle" fontSize="10" fill="#475569">底座</text>

      {/* 连接线 */}
      <path d="M480,230 L480,260" fill="none" stroke="#94a3b8" strokeWidth="1.5" strokeDasharray="4,3" />
      <path d="M300,170 L310,170" fill="none" stroke="#94a3b8" strokeWidth="3" />
    </g>
  );
}

// ==================== 主组件 ====================
const EquipmentDigitalTwin: React.FC<Props> = ({ equipmentId, equipmentName }) => {
  const [data, setData] = useState<TwinViewData | null>(null);
  const [loading, setLoading] = useState(false);
  const [hoveredSensor, setHoveredSensor] = useState<SensorReadingWithPosition | null>(null);
  const [tooltipPos, setTooltipPos] = useState<{ x: number; y: number }>({ x: 0, y: 0 });

  const fetchData = async () => {
    setLoading(true);
    try {
      const res = await digitalTwinApi.getTwinView(equipmentId);
      setData(res as unknown as TwinViewData);
    } catch (err) {
      console.error('获取数字孪生数据失败:', err);
    } finally {
      setLoading(false);
    }
  };

  React.useEffect(() => { if (equipmentId) fetchData(); }, [equipmentId]);
  React.useEffect(() => {
    const timer = setInterval(fetchData, 30000);
    return () => clearInterval(timer);
  }, [equipmentId]);

  const healthColor = useMemo(() => {
    if (!data?.healthScore) return '#d9d9d9';
    if (data.healthScore >= 80) return '#52c41a';
    if (data.healthScore >= 60) return '#faad14';
    return '#ff4d4f';
  }, [data?.healthScore]);

  const equipType = useMemo(() =>
    detectEquipmentType(data?.equipmentName || equipmentName || ''),
    [data?.equipmentName, equipmentName]
  );

  const handleMouseEnter = (sensor: SensorReadingWithPosition, e: React.MouseEvent) => {
    setHoveredSensor(sensor);
    const rect = (e.currentTarget as SVGElement).closest('svg')?.getBoundingClientRect();
    if (rect) {
      setTooltipPos({
        x: (sensor.positionX / 100) * rect.width + 20,
        y: (sensor.positionY / 100) * rect.height - 10,
      });
    }
  };

  const handleMouseLeave = () => setHoveredSensor(null);

  if (loading && !data) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', padding: 60 }}>
        <Spin size="large" tip="加载孪生数据..." />
      </div>
    );
  }

  if (!data) {
    return (
      <div style={{ textAlign: 'center', color: '#9ca3af', padding: 40 }}>
        暂无数字孪生数据
      </div>
    );
  }

  return (
    <div className={styles.container}>
      {/* 顶部栏 */}
      <div className={styles.header}>
        <span className={styles.title}>数字孪生 - {data.equipmentName || equipmentName}</span>
        <div className={styles.legend}>
          <span className={styles.legendItem}>
            <span className={styles.legendDot} style={{ background: '#52c41a' }} /> 正常
          </span>
          <span className={styles.legendItem}>
            <span className={styles.legendDot} style={{ background: '#faad14' }} /> 临界
          </span>
          <span className={styles.legendItem}>
            <span className={styles.legendDot} style={{ background: '#ff4d4f' }} /> 异常
          </span>
        </div>
      </div>

      {/* SVG 设备2D结构图 + 传感器热力点 */}
      <div className={styles.svgWrapper}>
        <svg viewBox="0 0 800 460" width="100%" height="100%" style={{ background: '#fff' }}>
          <text x="400" y="22" textAnchor="middle" fontSize="14" fill="#334155" fontWeight="600">
            {data.equipmentName || '设备'}{data.equipmentCode ? ` (${data.equipmentCode})` : ''} — 2D结构视图
          </text>

          <g transform="translate(0, 15)">
            {equipType === 'cnc' && <CncMachineStructure zones={data.zones} />}
            {equipType === 'pump' && <CentrifugalPumpStructure zones={data.zones} />}
            {equipType === 'generic' && <GenericEquipmentStructure zones={data.zones} equipmentName={data.equipmentName || equipmentName || ''} />}
          </g>

          {/* 传感器热力点叠加层 */}
          <g transform="translate(0, 15)">
            {data.sensors.map((sensor) => {
              const x = (sensor.positionX / 100) * 800;
              const y = (sensor.positionY / 100) * 460;
              const color = getHeatColor(sensor);
              const typeInfo = SENSOR_TYPE_MAP[sensor.sensorType] || SENSOR_TYPE_MAP.CUSTOM;
              const r = sensor.displayRadius || 14;
              const isHovered = hoveredSensor?.sensorCode === sensor.sensorCode;

              return (
                <g
                  key={sensor.sensorCode}
                  className={styles.sensorDot}
                  onMouseEnter={(e) => handleMouseEnter(sensor, e)}
                  onMouseLeave={handleMouseLeave}
                >
                  <circle cx={x} cy={y} r={r + 10} fill={color} opacity={0.12} />
                  <circle cx={x} cy={y} r={r + 5} fill={color} opacity={0.2} />
                  <circle
                    cx={x} cy={y} r={r}
                    fill={color}
                    opacity={0.9}
                    stroke={isHovered ? '#fff' : 'rgba(255,255,255,0.8)'}
                    strokeWidth={isHovered ? 3 : 1.5}
                  />
                  <text x={x} y={y + 4} textAnchor="middle" fontSize="10" fill="white" fontWeight="bold">
                    {typeInfo.icon}
                  </text>
                  <text x={x} y={y + r + 12} textAnchor="middle" fontSize="8" fill="#475569" fontWeight="500">
                    {sensor.sensorName?.slice(0, 8) || sensor.sensorCode.slice(0, 8)}
                  </text>
                </g>
              );
            })}
          </g>
        </svg>

        {/* 健康评分 */}
        <div className={styles.healthRing}>
          <div className={styles.healthValue} style={{ color: healthColor }}>
            {data.healthScore != null ? Math.round(data.healthScore) : '--'}
          </div>
          <div className={styles.healthLabel}>健康评分</div>
        </div>

        {/* 传感器悬浮提示 */}
        {hoveredSensor && (
          <div
            className={styles.sensorTooltip}
            style={{ left: tooltipPos.x, top: tooltipPos.y }}
          >
            <div className={styles.tooltipName}>
              {hoveredSensor.sensorName || hoveredSensor.sensorCode}
              {hoveredSensor.isAbnormal && (
                <Tag color="error" style={{ marginLeft: 6, fontSize: 10 }}>异常</Tag>
              )}
            </div>
            <div className={styles.tooltipRow}>
              类型: {hoveredSensor.sensorType}
              {hoveredSensor.zoneName && ` · 区域: ${hoveredSensor.zoneName}`}
            </div>
            <div className={styles.tooltipValue} style={{ color: getHeatColor(hoveredSensor) }}>
              {hoveredSensor.value != null
                ? `${hoveredSensor.value.toFixed(1)} ${hoveredSensor.unit}`
                : '无数据'}
            </div>
            {hoveredSensor.thresholdMin != null && hoveredSensor.thresholdMax != null && (
              <div className={styles.tooltipRow}>
                阈值: {hoveredSensor.thresholdMin} ~ {hoveredSensor.thresholdMax} {hoveredSensor.unit}
              </div>
            )}
          </div>
        )}
      </div>

      {/* 区域状态列表 */}
      {data.zones.length > 0 && (
        <div className={styles.zoneList}>
          {data.zones.map((zone) => {
            const cls =
              zone.status === 'CRITICAL' ? styles.zoneCritical :
              zone.status === 'WARNING' ? styles.zoneWarning :
              styles.zoneNormal;
            return (
              <span key={zone.zoneName} className={`${styles.zoneTag} ${cls}`}>
                {zone.zoneName} · {zone.sensorCount}传感器
                {zone.abnormalCount > 0 && ` · ${zone.abnormalCount}异常`}
              </span>
            );
          })}
        </div>
      )}
    </div>
  );
};

export default EquipmentDigitalTwin;
