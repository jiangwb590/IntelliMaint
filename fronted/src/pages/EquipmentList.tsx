import React, { useEffect, useState } from 'react';
import { Card, Row, Col, Progress, Tag, Button, Input, Select, Statistic, Badge, message, Modal, Upload, Alert, Table, Space, Drawer, Descriptions } from 'antd';
import {
  SearchOutlined,
  ToolOutlined,
  AlertOutlined,
  CheckCircleOutlined,
  WarningOutlined,
  RobotOutlined,
  ReloadOutlined,
  UploadOutlined,
  DownloadOutlined,
  EyeOutlined,
  LineChartOutlined,
} from '@ant-design/icons';
import type { UploadFile } from 'antd/es/upload/interface';
import { useNavigate } from 'react-router-dom';
import axios from '../services/api';
import { performanceApi, equipmentApi } from '@/services/performanceApi';
import styles from './EquipmentList.module.css';

const { Search } = Input;

interface Equipment {
  id: string;
  name: string;
  equipmentCode: string;
  model: string;
  manufacturer: string;
  location: string;
  status: string;
  faultCount: number;
  healthScore?: number;
  aiPrediction?: string;
  lastMaintenance?: string;
  nextMaintenance?: string;
  purchaseDate?: string;
  description?: string;
}

interface ImportResult {
  totalRows: number;
  successCount: number;
  updatedCount: number;
  failedCount: number;
  errors: Array<{
    rowNumber: number;
    equipmentName: string;
    equipmentCode: string;
    errorMessage: string;
  }>;
  importedIds: string[];
}

const EquipmentList: React.FC = () => {
  const [equipments, setEquipments] = useState<Equipment[]>([]);
  const [loading, setLoading] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('all');
  const [drawerVisible, setDrawerVisible] = useState(false);
  const [selectedEquipment, setSelectedEquipment] = useState<Equipment | null>(null);
  const navigate = useNavigate();

  // 导入相关状态
  const [importModalVisible, setImportModalVisible] = useState(false);
  const [fileList, setFileList] = useState<UploadFile[]>([]);
  const [importing, setImporting] = useState(false);
  const [importResult, setImportResult] = useState<ImportResult | null>(null);

  const loadEquipments = async () => {
    setLoading(true);
    try {
      const [equipmentRes, healthRes] = await Promise.all([
        axios.get('/equipment').catch(() => null),
        performanceApi.getEquipmentHealth().catch(() => null),
      ]);

      const healthMap = new Map<string, any>();
      if (healthRes && Array.isArray(healthRes)) {
        healthRes.forEach((h: any) => { healthMap.set(h.id || h.name, h); });
      } else if (healthRes?.data && Array.isArray(healthRes.data)) {
        healthRes.data.forEach((h: any) => { healthMap.set(h.id || h.name, h); });
      }

      let equipmentList: Equipment[] = [];
      if (equipmentRes && Array.isArray(equipmentRes)) {
        equipmentList = equipmentRes;
      } else if (equipmentRes?.data && Array.isArray(equipmentRes.data)) {
        equipmentList = equipmentRes.data;
      }

      const equipmentWithHealth = equipmentList.map((item: Equipment) => {
        const healthData = healthMap.get(item.id) || healthMap.get(item.name);
        return {
          ...item,
          healthScore: healthData?.healthScore || item.healthScore || 0,
          aiPrediction: healthData?.prediction || (item.faultCount > 0 ? '建议进行预防性维护' : undefined),
          lastMaintenance: item.lastMaintenance || healthData?.lastMaintenance,
          nextMaintenance: item.nextMaintenance || healthData?.nextMaintenance,
        };
      });

      const healthData = healthRes && Array.isArray(healthRes) ? healthRes : (healthRes?.data && Array.isArray(healthRes.data) ? healthRes.data : []);
      if (equipmentWithHealth.length === 0 && healthData.length > 0) {
        setEquipments(healthData.map((h: any, index: number) => ({
          id: h.id || String(index + 1),
          name: h.name || `设备${index + 1}`,
          equipmentCode: h.equipmentCode || `EQ-${String(index + 1).padStart(4, '0')}`,
          model: h.model || '-',
          manufacturer: h.manufacturer || '-',
          location: h.location || '-',
          status: h.status || 'normal',
          faultCount: h.status === 'warning' ? 1 : 0,
          healthScore: h.healthScore || 0,
          aiPrediction: h.prediction,
          lastMaintenance: h.lastMaintenance,
          nextMaintenance: h.nextMaintenance,
        })));
      } else {
        setEquipments(equipmentWithHealth);
      }
    } catch (error) {
      console.error('加载设备列表失败:', error);
      message.error('加载设备列表失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { loadEquipments(); }, []);

  const stats = {
    total: equipments.length,
    healthy: equipments.filter(e => (e.healthScore || 0) >= 85).length,
    warning: equipments.filter(e => (e.healthScore || 0) >= 70 && (e.healthScore || 0) < 85).length,
    danger: equipments.filter(e => (e.healthScore || 0) < 70).length,
  };

  const getHealthColor = (score: number) => {
    if (score >= 85) return '#10b981';
    if (score >= 70) return '#f59e0b';
    return '#ef4444';
  };

  const getHealthStatus = (score: number) => {
    if (score >= 85) return { text: '健康', color: 'success' };
    if (score >= 70) return { text: '需关注', color: 'warning' };
    return { text: '风险', color: 'error' };
  };

  const filteredEquipments = equipments.filter(item => {
    const matchKeyword = !keyword ||
      item.name.toLowerCase().includes(keyword.toLowerCase()) ||
      item.equipmentCode?.toLowerCase().includes(keyword.toLowerCase());
    const matchStatus = statusFilter === 'all' ||
      (statusFilter === 'healthy' && (item.healthScore || 0) >= 85) ||
      (statusFilter === 'warning' && (item.healthScore || 0) >= 70 && (item.healthScore || 0) < 85) ||
      (statusFilter === 'danger' && (item.healthScore || 0) < 70);
    return matchKeyword && matchStatus;
  });

  const showDrawer = (record: Equipment) => {
    setSelectedEquipment(record);
    setDrawerVisible(true);
  };

  const handleImport = async () => {
    if (fileList.length === 0) { message.warning('请选择要导入的Excel文件'); return; }
    const file = fileList[0].originFileObj;
    if (!file) { message.error('文件获取失败，请重新选择'); return; }
    setImporting(true);
    try {
      const result = await equipmentApi.importFromExcel(file) as unknown as ImportResult;
      setImportResult(result);
      message.success(`导入完成：成功${result.successCount}条，更新${result.updatedCount}条，失败${result.failedCount}条`);
      loadEquipments();
    } catch (error: any) {
      message.error(error.message || '导入失败');
    } finally {
      setImporting(false);
    }
  };

  const handleDownloadTemplate = async () => {
    try {
      const blob = await equipmentApi.downloadTemplate();
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = '设备台账导入模板.xlsx';
      document.body.appendChild(a);
      a.click();
      window.URL.revokeObjectURL(url);
      document.body.removeChild(a);
    } catch (error) { message.error('下载模板失败'); }
  };

  const handleCloseImportModal = () => {
    setImportModalVisible(false);
    setFileList([]);
    setImportResult(null);
  };

  const columns = [
    {
      title: '设备名称',
      dataIndex: 'name',
      key: 'name',
      width: 200,
      render: (text: string, record: Equipment) => (
        <div>
          <div style={{ fontWeight: 500, color: 'var(--text-primary)' }}>{text}</div>
          <div style={{ fontSize: 12, color: 'var(--text-tertiary)' }}>{record.equipmentCode}</div>
        </div>
      ),
    },
    {
      title: '健康度',
      dataIndex: 'healthScore',
      key: 'healthScore',
      width: 180,
      sorter: (a: Equipment, b: Equipment) => (a.healthScore || 0) - (b.healthScore || 0),
      render: (score: number) => (
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <Progress
            percent={score || 0}
            strokeColor={getHealthColor(score || 0)}
            size="small"
            style={{ width: 100, marginBottom: 0 }}
          />
          <span style={{ fontWeight: 600, color: getHealthColor(score || 0), fontSize: 13 }}>
            {score || 0}
          </span>
        </div>
      ),
    },
    {
      title: '状态',
      key: 'status',
      width: 100,
      render: (_: any, record: Equipment) => {
        const hs = getHealthStatus(record.healthScore || 0);
        return <Badge status={hs.color as any} text={hs.text} />;
      },
    },
    {
      title: '型号',
      dataIndex: 'model',
      key: 'model',
      width: 120,
      render: (text: string) => text || '-',
    },
    {
      title: '位置',
      dataIndex: 'location',
      key: 'location',
      width: 140,
      render: (text: string) => text || '-',
    },
    {
      title: '故障次数',
      dataIndex: 'faultCount',
      key: 'faultCount',
      width: 90,
      sorter: (a: Equipment, b: Equipment) => a.faultCount - b.faultCount,
      render: (count: number) => (
        <span style={{ color: count > 0 ? '#ef4444' : '#10b981', fontWeight: 500 }}>
          {count}
        </span>
      ),
    },
    {
      title: 'AI预测',
      dataIndex: 'aiPrediction',
      key: 'aiPrediction',
      width: 200,
      ellipsis: true,
      render: (text: string) => text ? (
        <span style={{ fontSize: 12 }}><RobotOutlined style={{ color: '#6366f1', marginRight: 4 }} />{text}</span>
      ) : <span style={{ color: 'var(--text-tertiary)' }}>-</span>,
    },
    {
      title: '操作',
      key: 'action',
      width: 140,
      render: (_: any, record: Equipment) => (
        <Space size="small">
          <Button type="link" size="small" icon={<EyeOutlined />} onClick={() => showDrawer(record)}>详情</Button>
          <Button type="link" size="small" icon={<LineChartOutlined />} onClick={() => navigate(`/equipment/${record.id}`)}>监控</Button>
        </Space>
      ),
    },
  ];

  return (
    <div className={styles.container}>
      {/* 统计概览 */}
      <Row gutter={16} className={styles.statsRow}>
        <Col xs={12} sm={6}>
          <Card className={styles.statCard}>
            <Statistic title="设备总数" value={stats.total} prefix={<ToolOutlined />} />
          </Card>
        </Col>
        <Col xs={12} sm={6}>
          <Card className={styles.statCard}>
            <Statistic title="健康设备" value={stats.healthy} prefix={<CheckCircleOutlined style={{ color: '#10b981' }} />} valueStyle={{ color: '#10b981' }} />
          </Card>
        </Col>
        <Col xs={12} sm={6}>
          <Card className={styles.statCard}>
            <Statistic title="需关注" value={stats.warning} prefix={<WarningOutlined style={{ color: '#f59e0b' }} />} valueStyle={{ color: '#f59e0b' }} />
          </Card>
        </Col>
        <Col xs={12} sm={6}>
          <Card className={styles.statCard}>
            <Statistic title="高风险" value={stats.danger} prefix={<AlertOutlined style={{ color: '#ef4444' }} />} valueStyle={{ color: '#ef4444' }} />
          </Card>
        </Col>
      </Row>

      {/* 筛选栏 */}
      <div className={styles.filterBar}>
        <Search placeholder="搜索设备名称或编号" allowClear onSearch={setKeyword} style={{ width: 300 }} prefix={<SearchOutlined />} />
        <Select value={statusFilter} onChange={setStatusFilter} style={{ width: 150 }}>
          <Select.Option value="all">全部状态</Select.Option>
          <Select.Option value="healthy">健康</Select.Option>
          <Select.Option value="warning">需关注</Select.Option>
          <Select.Option value="danger">高风险</Select.Option>
        </Select>
        <Button icon={<ReloadOutlined />} onClick={loadEquipments}>刷新</Button>
        <Button type="primary" icon={<UploadOutlined />} onClick={() => setImportModalVisible(true)}>导入设备</Button>
      </div>

      {/* 设备表格 */}
      <Table
        columns={columns}
        dataSource={filteredEquipments}
        loading={loading}
        rowKey="id"
        pagination={{ pageSize: 15, showSizeChanger: true, showTotal: (total) => `共 ${total} 台设备` }}
        onRow={(record) => ({ onDoubleClick: () => showDrawer(record) })}
      />

      {/* 设备详情 Drawer */}
      <Drawer
        title={selectedEquipment?.name}
        placement="right"
        width={480}
        open={drawerVisible}
        onClose={() => setDrawerVisible(false)}
        extra={
          <Button type="primary" onClick={() => { if (selectedEquipment) navigate(`/equipment/${selectedEquipment.id}`); }}>
            完整监控
          </Button>
        }
      >
        {selectedEquipment && (
          <div>
            {/* 健康度展示 */}
            <div style={{ textAlign: 'center', marginBottom: 24 }}>
              <Progress
                type="dashboard"
                percent={selectedEquipment.healthScore || 0}
                strokeColor={getHealthColor(selectedEquipment.healthScore || 0)}
                format={(percent) => (
                  <div>
                    <div style={{ fontSize: 28, fontWeight: 700, color: getHealthColor(percent!) }}>{percent}</div>
                    <div style={{ fontSize: 12, color: 'var(--text-tertiary)' }}>健康评分</div>
                  </div>
                )}
                size={160}
              />
            </div>

            <Descriptions column={1} bordered size="small">
              <Descriptions.Item label="设备编码">{selectedEquipment.equipmentCode}</Descriptions.Item>
              <Descriptions.Item label="型号">{selectedEquipment.model || '-'}</Descriptions.Item>
              <Descriptions.Item label="制造商">{selectedEquipment.manufacturer || '-'}</Descriptions.Item>
              <Descriptions.Item label="位置">{selectedEquipment.location || '-'}</Descriptions.Item>
              <Descriptions.Item label="状态">
                <Badge status={getHealthStatus(selectedEquipment.healthScore || 0).color as any} text={getHealthStatus(selectedEquipment.healthScore || 0).text} />
              </Descriptions.Item>
              <Descriptions.Item label="故障次数">
                <span style={{ color: selectedEquipment.faultCount > 0 ? '#ef4444' : '#10b981', fontWeight: 500 }}>
                  {selectedEquipment.faultCount} 次
                </span>
              </Descriptions.Item>
              <Descriptions.Item label="上次保养">{selectedEquipment.lastMaintenance || '-'}</Descriptions.Item>
              <Descriptions.Item label="下次保养">{selectedEquipment.nextMaintenance || '-'}</Descriptions.Item>
            </Descriptions>

            {selectedEquipment.aiPrediction && (
              <Card size="small" style={{ marginTop: 16 }} title={<span><RobotOutlined style={{ color: '#6366f1', marginRight: 4 }} />AI 预测</span>}>
                <div style={{ fontSize: 13, color: 'var(--text-secondary)' }}>{selectedEquipment.aiPrediction}</div>
              </Card>
            )}

            {selectedEquipment.description && (
              <Card size="small" style={{ marginTop: 12 }} title="设备描述">
                <div style={{ fontSize: 13, color: 'var(--text-secondary)' }}>{selectedEquipment.description}</div>
              </Card>
            )}
          </div>
        )}
      </Drawer>

      {/* 设备导入Modal */}
      <Modal
        title="批量导入设备台账"
        open={importModalVisible}
        onCancel={handleCloseImportModal}
        width={700}
        footer={[
          <Button key="cancel" onClick={handleCloseImportModal}>取消</Button>,
          <Button key="template" icon={<DownloadOutlined />} onClick={handleDownloadTemplate}>下载模板</Button>,
          <Button key="import" type="primary" loading={importing} onClick={handleImport} disabled={fileList.length === 0}>开始导入</Button>,
        ]}
      >
        <Alert message="导入说明" description={<div><p>1. 请先下载导入模板，按模板格式填写设备信息</p><p>2. 设备名称为必填字段，设备编码用于唯一标识设备</p><p>3. 如果设备编码已存在，将更新该设备信息</p></div>} type="info" showIcon style={{ marginBottom: 16 }} />
        <Upload beforeUpload={(file) => { const uploadFile = file as unknown as UploadFile; uploadFile.originFileObj = file; setFileList([uploadFile]); return false; }} onRemove={() => setFileList([])} fileList={fileList} accept=".xlsx,.xls" maxCount={1}>
          <Button icon={<UploadOutlined />}>选择Excel文件</Button>
        </Upload>
        {importResult && (
          <div style={{ marginTop: 16 }}>
            <Alert message="导入结果" description={<div><p>总计: {importResult.totalRows} 条</p><p style={{ color: '#10b981' }}>新增成功: {importResult.successCount} 条</p><p style={{ color: '#f59e0b' }}>更新已有: {importResult.updatedCount} 条</p><p style={{ color: '#ef4444' }}>失败: {importResult.failedCount} 条</p></div>} type={importResult.failedCount > 0 ? 'warning' : 'success'} showIcon />
            {importResult.errors.length > 0 && (
              <Table style={{ marginTop: 12 }} size="small" dataSource={importResult.errors} columns={[{ title: '行号', dataIndex: 'rowNumber', width: 60 }, { title: '设备名称', dataIndex: 'equipmentName', width: 120 }, { title: '设备编码', dataIndex: 'equipmentCode', width: 120 }, { title: '错误信息', dataIndex: 'errorMessage' }]} rowKey="rowNumber" pagination={false} scroll={{ y: 150 }} />
            )}
          </div>
        )}
      </Modal>
    </div>
  );
};

export default EquipmentList;
