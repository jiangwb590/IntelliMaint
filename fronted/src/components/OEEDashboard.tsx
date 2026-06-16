import React, { useState, useEffect, useCallback } from 'react';
import { Card, Row, Col, DatePicker, Select, message, Spin } from 'antd';
import { DashboardOutlined, LineChartOutlined, BarChartOutlined } from '@ant-design/icons';
import OEEGaugeChart from './OEEGaugeChart';
import OEETrendChart from './OEETrendChart';
import OEEComparisonChart from './OEEComparisonChart';
import { oeeApi, OeeGaugeData, OeeTrendPoint, OeeOverview } from '../services/oeeApi';
import styles from './OEEDashboard.module.css';

const { RangePicker } = DatePicker;

const OEEDashboard: React.FC = () => {
  const [overview, setOverview] = useState<OeeOverview | null>(null);
  const [gaugeData, setGaugeData] = useState<OeeGaugeData | null>(null);
  const [trendData, setTrendData] = useState<OeeTrendPoint[]>([]);
  const [loading, setLoading] = useState(true);
  const [selectedEquipment, setSelectedEquipment] = useState<string>('');

  // 格式化日期为 YYYY-MM-DD
  const formatDate = (d: Date) => d.toISOString().slice(0, 10);

  // 获取OEE概览数据（含设备列表）
  const fetchOverview = useCallback(async () => {
    try {
      const res = await oeeApi.getOverview();
      setOverview(res as unknown as OeeOverview);

      // 如果有设备，默认选择第一个查看详情
      const list = (res as unknown as OeeOverview)?.equipmentList;
      if (list && list.length > 0 && !selectedEquipment) {
        setSelectedEquipment(list[0].equipmentId);
      }
    } catch (err) {
      console.error('获取OEE概览失败:', err);
    }
  }, [selectedEquipment]);

  // 获取单设备OEE仪表盘数据
  const fetchGaugeData = useCallback(async () => {
    if (!selectedEquipment) return;
    try {
      const res = await oeeApi.getEquipmentOee(selectedEquipment);
      setGaugeData(res as unknown as OeeGaugeData);
    } catch (err) {
      console.error('获取OEE仪表数据失败:', err);
    }
  }, [selectedEquipment]);

  // 获取趋势数据（默认近30天）
  const fetchTrendData = useCallback(async () => {
    if (!selectedEquipment) return;
    const end = new Date();
    const start = new Date();
    start.setDate(start.getDate() - 30);
    try {
      const res = await oeeApi.getTrend(
        selectedEquipment,
        formatDate(start),
        formatDate(end)
      );
      setTrendData((res as unknown as OeeTrendPoint[]) || []);
    } catch (err) {
      console.error('获取OEE趋势失败:', err);
    }
  }, [selectedEquipment]);

  // 统一加载
  useEffect(() => {
    const loadAll = async () => {
      setLoading(true);
      await fetchOverview();
      setLoading(false);
    };
    loadAll();
  }, []);

  useEffect(() => {
    if (selectedEquipment) {
      Promise.all([fetchGaugeData(), fetchTrendData()]);
    }
  }, [selectedEquipment, fetchGaugeData, fetchTrendData]);

  // 设备下拉选项
  const equipmentOptions = (overview?.equipmentList || []).map(e => ({
    label: e.equipmentName || e.equipmentCode || e.equipmentId.slice(0, 8),
    value: e.equipmentId,
  }));

  // 趋势日期范围变更
  const handleRangeChange = async (_: any, dateStrings: [string, string]) => {
    if (!selectedEquipment || !dateStrings[0] || !dateStrings[1]) return;
    try {
      const res = await oeeApi.getTrend(selectedEquipment, dateStrings[0], dateStrings[1]);
      setTrendData((res as unknown as OeeTrendPoint[]) || []);
    } catch (err) {
      message.error('获取趋势数据失败');
    }
  };

  if (loading) {
    return (
      <div className={styles.loadingWrap}>
        <Spin size="large" tip="加载OEE数据..." />
      </div>
    );
  }

  return (
    <div className={styles.container}>
      {/* 顶部筛选栏 */}
      <div className={styles.filterBar}>
        <div className={styles.filterLabel}>
          <DashboardOutlined /> OEE 综合看板
        </div>
        <div className={styles.filterControls}>
          <Select
            value={selectedEquipment || undefined}
            placeholder="选择设备"
            onChange={setSelectedEquipment}
            options={equipmentOptions}
            style={{ width: 200 }}
            allowClear
          />
        </div>
      </div>

      {/* 概览统计卡片 */}
      <Row gutter={[16, 12]} className={styles.summaryRow}>
        <Col xs={12} sm={6}>
          <div className={styles.summaryCard}>
            <div className={styles.summaryValue} style={{ color: '#667eea' }}>
              {((overview?.avgOee || 0) * 100).toFixed(1)}%
            </div>
            <div className={styles.summaryLabel}>平均OEE</div>
          </div>
        </Col>
        <Col xs={12} sm={6}>
          <div className={styles.summaryCard}>
            <div className={styles.summaryValue} style={{ color: '#52c41a' }}>
              {((overview?.avgAvailability || 0) * 100).toFixed(1)}%
            </div>
            <div className={styles.summaryLabel}>平均可用率</div>
          </div>
        </Col>
        <Col xs={12} sm={6}>
          <div className={styles.summaryCard}>
            <div className={styles.summaryValue} style={{ color: '#faad14' }}>
              {((overview?.avgPerformance || 0) * 100).toFixed(1)}%
            </div>
            <div className={styles.summaryLabel}>平均性能率</div>
          </div>
        </Col>
        <Col xs={12} sm={6}>
          <div className={styles.summaryCard}>
            <div className={styles.summaryValue} style={{ color: '#1890ff' }}>
              {((overview?.avgQuality || 0) * 100).toFixed(1)}%
            </div>
            <div className={styles.summaryLabel}>平均良品率</div>
          </div>
        </Col>
      </Row>

      {/* OEE仪表盘 + 趋势图 */}
      <Row gutter={[16, 16]} className={styles.chartRow}>
        <Col xs={24} lg={10}>
          <Card
            className={styles.chartCard}
            title={<span className={styles.cardTitle}><DashboardOutlined /> OEE 仪表盘</span>}
            size="small"
          >
            <OEEGaugeChart data={gaugeData} loading={!gaugeData && !!selectedEquipment} />
          </Card>
        </Col>
        <Col xs={24} lg={14}>
          <Card
            className={styles.chartCard}
            title={
              <div className={styles.cardTitleRow}>
                <span className={styles.cardTitle}><LineChartOutlined /> OEE 趋势</span>
                <RangePicker
                  size="small"
                  onChange={handleRangeChange}
                  style={{ width: 240 }}
                />
              </div>
            }
            size="small"
          >
            <OEETrendChart data={trendData} loading={trendData.length === 0 && !!selectedEquipment} />
          </Card>
        </Col>
      </Row>

      {/* 设备OEE对比 */}
      <Card
        className={styles.chartCard}
        title={<span className={styles.cardTitle}><BarChartOutlined /> 设备OEE对比</span>}
        size="small"
      >
        <OEEComparisonChart
          equipmentList={overview?.equipmentList || []}
          loading={!overview}
        />
      </Card>
    </div>
  );
};

export default OEEDashboard;
