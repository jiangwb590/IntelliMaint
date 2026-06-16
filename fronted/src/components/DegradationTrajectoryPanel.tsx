import React, { useEffect, useState, useCallback } from 'react';
import { Card, Select, Button, Space, Spin, Empty, message } from 'antd';
import { ReloadOutlined, CameraOutlined } from '@ant-design/icons';
import { degradationApi, DegradationTrajectory, DegradationRateData, RULProjection } from '@/services/degradationApi';
import TrajectoryChart from '@/components/degradation/TrajectoryChart';
import DegradationPhaseIndicator from '@/components/degradation/DegradationPhaseIndicator';
import DegradationRateChart from '@/components/degradation/DegradationRateChart';
import RULProjectionChart from '@/components/degradation/RULProjectionChart';
import MultiParamCompareChart from '@/components/degradation/MultiParamCompareChart';
import styles from './DegradationTrajectoryPanel.module.css';

interface DegradationTrajectoryPanelProps {
  equipmentId: string;
  equipmentName?: string;
}

const TIME_RANGE_OPTIONS = [
  { label: '7天', value: 7 },
  { label: '30天', value: 30 },
  { label: '90天', value: 90 },
  { label: '180天', value: 180 },
];

const DegradationTrajectoryPanel: React.FC<DegradationTrajectoryPanelProps> = ({
  equipmentId, equipmentName
}) => {
  const [loading, setLoading] = useState(false);
  const [days, setDays] = useState(30);
  const [trajectory, setTrajectory] = useState<DegradationTrajectory | null>(null);
  const [rateData, setRateData] = useState<DegradationRateData | null>(null);
  const [rulData, setRulData] = useState<RULProjection | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [trajRes, rateRes, rulRes] = await Promise.allSettled([
        degradationApi.getTrajectory(equipmentId, days),
        degradationApi.getRate(equipmentId, Math.min(days, 14)),
        degradationApi.getRUL(equipmentId),
      ]);

      if (trajRes.status === 'fulfilled') setTrajectory(trajRes.value as unknown as DegradationTrajectory);
      if (rateRes.status === 'fulfilled') setRateData(rateRes.value as unknown as DegradationRateData);
      if (rulRes.status === 'fulfilled') setRulData(rulRes.value as unknown as RULProjection);
    } catch (e) {
      console.error('加载退化轨迹数据失败:', e);
      message.error('加载退化轨迹数据失败');
    } finally {
      setLoading(false);
    }
  }, [equipmentId, days]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCaptureSnapshot = async () => {
    try {
      await degradationApi.captureSnapshot(equipmentId);
      message.success('快照已触发，请稍后刷新查看');
      setTimeout(loadData, 3000);
    } catch {
      message.error('快照触发失败');
    }
  };

  const hasData = trajectory && (trajectory.snapshots?.length > 0 || trajectory.currentPhase);

  return (
    <div className={styles.panel}>
      <div className={styles.header}>
        <div className={styles.headerActions}>
          <span style={{ fontSize: 13, color: '#8c8c8c' }}>时间范围:</span>
          <Select
            value={days}
            onChange={setDays}
            options={TIME_RANGE_OPTIONS}
            style={{ width: 100 }}
            size="small"
          />
          <Button icon={<ReloadOutlined />} size="small" onClick={loadData} loading={loading}>
            刷新
          </Button>
          <Button icon={<CameraOutlined />} size="small" onClick={handleCaptureSnapshot}>
            捕获快照
          </Button>
        </div>
      </div>

      <Spin spinning={loading}>
        {hasData ? (
          <>
            {/* 退化阶段指示器 */}
            <div className={styles.section}>
              <DegradationPhaseIndicator
                currentPhase={trajectory!.currentPhase}
                healthScore={trajectory!.snapshots?.length > 0
                  ? trajectory!.snapshots[trajectory!.snapshots.length - 1].healthScore
                  : null}
                degradationRate={trajectory!.degradationRate}
                remainingUsefulLifeHours={trajectory!.remainingUsefulLifeHours}
              />
            </div>

            {/* 退化轨迹主曲线 */}
            <Card title="退化轨迹" size="small" className={styles.section}>
              <TrajectoryChart data={trajectory} loading={loading} />
            </Card>

            {/* 退化速率 + RUL投影 并排 */}
            <div className={styles.row}>
              <Card title="退化速率" size="small" className={styles.section}>
                <DegradationRateChart data={rateData} loading={loading} />
              </Card>
              <Card title="RUL预测投影" size="small" className={styles.section}>
                <RULProjectionChart
                  rulData={rulData}
                  trajectoryData={trajectory}
                  loading={loading}
                />
              </Card>
            </div>

            {/* 多参数退化对比 */}
            <Card title="多参数退化对比" size="small" className={styles.section}>
              <MultiParamCompareChart data={trajectory} loading={loading} />
            </Card>
          </>
        ) : (
          <div className={styles.emptyState}>
            <Empty
              description={'暂无退化轨迹数据，点击"捕获快照"开始记录'}
              image={Empty.PRESENTED_IMAGE_SIMPLE}
            />
          </div>
        )}
      </Spin>
    </div>
  );
};

export default DegradationTrajectoryPanel;
