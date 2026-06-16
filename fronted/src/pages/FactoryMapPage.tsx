import React, { useCallback, useEffect, useState, Suspense } from 'react';
import { useNavigate } from 'react-router-dom';
import { Spin, Empty, Modal, Select, message, Progress } from 'antd';
import {
  DashboardOutlined,
  HeartOutlined,
  WarningOutlined,
  StopOutlined,
  RightOutlined,
  DownOutlined,
} from '@ant-design/icons';
import axios from '@/services/api';
import {
  FactoryOverviewDTO,
  FactoryMapViewDTO,
  PositionCreateDTO,
  factoryMapApi,
  getHealthColor,
  HEALTH_COLORS,
} from '@/services/factoryMapApi';
import Factory3DScene from '@/components/Factory3DScene';
import MapToolbar from '@/components/MapToolbar';
import MapLegend from '@/components/MapLegend';
import styles from './FactoryMapPage.module.css';

/** 迷你环形健康仪表 */
const MiniHealthGauge: React.FC<{ healthy: number; total: number; size?: number }> = ({
  healthy, total, size = 28,
}) => {
  const pct = total > 0 ? (healthy / total) * 100 : 0;
  const color = pct >= 80 ? HEALTH_COLORS.healthy : pct >= 60 ? HEALTH_COLORS.warning : HEALTH_COLORS.critical;
  const r = (size - 4) / 2;
  const circ = 2 * Math.PI * r;
  const filled = circ * (pct / 100);

  return (
    <svg width={size} height={size} className={styles.healthGauge}>
      <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="rgba(0,0,0,0.08)" strokeWidth={2.5} />
      <circle
        cx={size / 2} cy={size / 2} r={r} fill="none"
        stroke={color} strokeWidth={2.5}
        strokeDasharray={`${filled} ${circ - filled}`}
        strokeDashoffset={circ * 0.25}
        strokeLinecap="round"
      />
    </svg>
  );
};

const KPI_ITEMS = [
  { key: 'totalEquipment', label: '总设备', color: '#667eea', icon: DashboardOutlined },
  { key: 'healthyCount', label: '健康', color: HEALTH_COLORS.healthy, icon: HeartOutlined },
  { key: 'warningCount', label: '关注', color: HEALTH_COLORS.warning, icon: WarningOutlined },
  { key: 'criticalCount', label: '危险', color: HEALTH_COLORS.critical, icon: StopOutlined },
] as const;

const FactoryMapPage: React.FC = () => {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [overview, setOverview] = useState<FactoryOverviewDTO | null>(null);
  const [viewData, setViewData] = useState<FactoryMapViewDTO | null>(null);
  const [selectedWorkshop, setSelectedWorkshop] = useState<string | null>(null);
  const [selectedFloor, setSelectedFloor] = useState<string | null>(null);
  const [editMode, setEditMode] = useState(false);
  const [addModalVisible, setAddModalVisible] = useState(false);
  const [equipmentList, setEquipmentList] = useState<any[]>([]);
  const [selectedEquipmentId, setSelectedEquipmentId] = useState<string | null>(null);

  const loadOverview = useCallback(async () => {
    try {
      const data = await factoryMapApi.getOverview();
      setOverview(data);
      if (data.workshops.length > 0 && !selectedWorkshop) {
        const ws = data.workshops[0];
        setSelectedWorkshop(ws.id);
        if (ws.floors.length > 0) {
          setSelectedFloor(ws.floors[0].id);
        }
      }
    } catch (e) {
      console.error('加载工厂概览失败', e);
    }
  }, [selectedWorkshop]);

  const loadFloorView = useCallback(async () => {
    if (!selectedFloor) return;
    setLoading(true);
    try {
      const data = await factoryMapApi.getFloorView(selectedFloor);
      setViewData(data);
    } catch (e) {
      console.error('加载楼层视图失败', e);
    } finally {
      setLoading(false);
    }
  }, [selectedFloor]);

  useEffect(() => { loadOverview(); }, []);

  useEffect(() => {
    loadFloorView();
    const timer = setInterval(loadFloorView, 30000);
    return () => clearInterval(timer);
  }, [selectedFloor]);

  const handleMarkerClick = (equipmentId: string) => navigate(`/equipment/${equipmentId}`);

  const handlePositionChange = async (positionId: string, x: number, y: number) => {
    try {
      await factoryMapApi.updatePosition(positionId, {
        positionX: Math.round(x * 10) / 10,
        positionY: Math.round(y * 10) / 10,
      });
      if (viewData) {
        setViewData({
          ...viewData,
          equipmentMarkers: viewData.equipmentMarkers.map(m =>
            m.positionId === positionId
              ? { ...m, positionX: Math.round(x * 10) / 10, positionY: Math.round(y * 10) / 10 }
              : m
          ),
        });
      }
    } catch (e) {
      console.error('更新位置失败', e);
    }
  };

  const handleAutoLayout = async () => {
    if (!selectedFloor) return;
    try {
      await factoryMapApi.autoLayout(selectedFloor);
      message.success('自动布局完成');
      loadFloorView();
    } catch (e) {
      message.error('自动布局失败');
    }
  };

  const handleAddEquipment = async () => {
    try {
      const res = await axios.get('/equipment');
      const equipments = Array.isArray(res) ? res : [];
      const existingIds = new Set(viewData?.equipmentMarkers.map(m => m.equipmentId) || []);
      const available = equipments.filter((e: any) => !existingIds.has(e.id));
      setEquipmentList(available);
      setAddModalVisible(true);
    } catch (e) {
      message.error('获取设备列表失败');
    }
  };

  const handleAddSubmit = async () => {
    if (!selectedFloor || !selectedEquipmentId) return;
    const eq = equipmentList.find((e: any) => e.id === selectedEquipmentId);
    if (!eq) return;
    try {
      const data: PositionCreateDTO = {
        equipmentId: selectedEquipmentId,
        positionX: 50, positionY: 50,
        equipmentCode: eq.equipmentCode,
        equipmentName: eq.name,
      };
      await factoryMapApi.addPosition(selectedFloor, data);
      message.success('设备已添加到地图');
      setAddModalVisible(false);
      setSelectedEquipmentId(null);
      loadFloorView();
    } catch (e) {
      message.error('添加设备失败');
    }
  };

  const handleFullscreen = () => {
    const el = document.getElementById('factory-map-view');
    if (el) {
      if (document.fullscreenElement) document.exitFullscreen();
      else el.requestFullscreen();
    }
  };

  const stats = viewData?.statistics || overview?.workspaceStats;
  const total = stats?.totalEquipment || 0;

  return (
    <div className={styles.page}>
      {/* 左侧面板 */}
      <div className={styles.sidebar}>
        <div className={styles.sidebarHeader}>
          <h3 className={styles.sidebarTitle}>车间地图</h3>
        </div>

        {/* KPI 卡片 2x2 网格 */}
        <div className={styles.statsGrid}>
          {KPI_ITEMS.map((item, idx) => {
            const value = stats?.[item.key] || 0;
            const Icon = item.icon;
            return (
              <div key={item.key} className={styles.kpiCard} style={{ animationDelay: `${idx * 80}ms` }}>
                <div className={styles.kpiIconWrap} style={{ background: `${item.color}15` }}>
                  <Icon style={{ color: item.color, fontSize: 16 }} />
                </div>
                <div className={styles.kpiContent}>
                  <span className={styles.kpiValue} style={{ color: item.color }}>{value}</span>
                  <span className={styles.kpiLabel}>{item.label}</span>
                </div>
                <Progress
                  percent={total > 0 ? Math.round((value / total) * 100) : 0}
                  showInfo={false}
                  strokeColor={item.color}
                  trailColor="rgba(0,0,0,0.04)"
                  size={2}
                  className={styles.kpiProgress}
                />
              </div>
            );
          })}
        </div>

        {/* 车间列表 */}
        <div className={styles.workshopList}>
          {overview?.workshops.map(ws => {
            const expanded = ws.id === selectedWorkshop;
            return (
              <div key={ws.id} className={styles.workshopItem}>
                <div
                  className={`${styles.workshopHeader} ${expanded ? styles.workshopActive : ''}`}
                  onClick={() => {
                    setSelectedWorkshop(ws.id);
                    if (ws.floors.length > 0) setSelectedFloor(ws.floors[0].id);
                  }}
                >
                  <MiniHealthGauge healthy={ws.floors.reduce((s, f) => s + f.healthyCount, 0)} total={ws.totalEquipment} />
                  <span className={styles.workshopName}>{ws.name}</span>
                  <span className={styles.workshopCount}>{ws.totalEquipment}台</span>
                  {expanded ? <DownOutlined className={styles.chevron} /> : <RightOutlined className={styles.chevron} />}
                </div>
                {expanded && ws.floors.length > 0 && (
                  <div className={styles.floorList}>
                    {ws.floors.map(floor => (
                      <div
                        key={floor.id}
                        className={`${styles.floorItem} ${floor.id === selectedFloor ? styles.floorActive : ''}`}
                        onClick={() => setSelectedFloor(floor.id)}
                      >
                        <span className={styles.floorName}>{floor.name}</span>
                        <span className={styles.floorDots}>
                          {floor.healthyCount > 0 && <span className={styles.dotHealthy} />}
                          {floor.warningCount > 0 && <span className={styles.dotWarning} />}
                          {floor.criticalCount > 0 && <span className={styles.dotCritical} />}
                          <span className={styles.floorEqCount}>{floor.equipmentCount}</span>
                        </span>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </div>

        {(!overview || overview.workshops.length === 0) && (
          <Empty description="暂无车间数据" style={{ marginTop: 40 }} image={Empty.PRESENTED_IMAGE_SIMPLE} />
        )}
      </div>

      {/* 右侧3D地图视图 */}
      <div className={styles.main} id="factory-map-view">
        <MapToolbar
          editMode={editMode}
          onEditModeChange={setEditMode}
          onRefresh={loadFloorView}
          onAutoLayout={handleAutoLayout}
          onAddEquipment={handleAddEquipment}
          onFullscreen={handleFullscreen}
        />
        <Spin spinning={loading}>
          {viewData ? (
            <div style={{ width: '100%', height: 'calc(100vh - 180px)', minHeight: 500, borderRadius: 12, overflow: 'hidden' }}>
              <Suspense fallback={<div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', height: '100%' }}><Spin size="large" /></div>}>
                <Factory3DScene
                  viewLevel="floor"
                  workshops={[]}
                  selectedWorkshop={null}
                  selectedFloor={null}
                  markers={viewData.equipmentMarkers}
                  onMarkerClick={(marker) => handleMarkerClick(marker.equipmentId)}
                  selectedId={selectedEquipmentId}
                />
              </Suspense>
            </div>
          ) : (
            <div className={styles.emptyMap}>
              <Empty description="请选择车间和楼层查看地图" image={Empty.PRESENTED_IMAGE_SIMPLE} />
            </div>
          )}
        </Spin>
        <MapLegend />
      </div>

      <Modal
        title="添加设备到地图"
        open={addModalVisible}
        onCancel={() => { setAddModalVisible(false); setSelectedEquipmentId(null); }}
        onOk={handleAddSubmit}
        okButtonProps={{ disabled: !selectedEquipmentId }}
      >
        <Select
          style={{ width: '100%' }}
          placeholder="选择设备"
          value={selectedEquipmentId}
          onChange={setSelectedEquipmentId}
          showSearch
          optionFilterProp="children"
        >
          {equipmentList.map((eq: any) => (
            <Select.Option key={eq.id} value={eq.id}>
              {eq.name} ({eq.equipmentCode || eq.id})
            </Select.Option>
          ))}
        </Select>
        {equipmentList.length === 0 && (
          <Empty description="所有设备已在地图上" image={Empty.PRESENTED_IMAGE_SIMPLE} style={{ marginTop: 16 }} />
        )}
      </Modal>
    </div>
  );
};

export default FactoryMapPage;
