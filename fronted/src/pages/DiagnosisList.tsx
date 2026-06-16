import React, { useEffect, useState } from 'react';
import { Table, Button, Tag, Space, message, Input, Select } from 'antd';
import { SearchOutlined, EyeOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { faultCaseApi } from '../services/faultCaseApi';
import styles from './DiagnosisList.module.css';

interface FaultCaseDiagnosis {
  id: string;
  title: string;
  description: string;
  status: string;
  riskLevel: string;
  diagnosisConfidence: number | null;
  diagnosisExplanation: string | null;
  sopProgress: number | null;
  equipmentId: string;
  createdAt: string;
}

const statusLabels: Record<string, { text: string; color: string }> = {
  PENDING_DIAGNOSIS: { text: '待诊断', color: 'default' },
  IN_PROGRESS: { text: '处理中', color: 'processing' },
  TO_VERIFY: { text: '待验证', color: 'warning' },
  CLOSED: { text: '已闭环', color: 'success' },
};

const riskLabels: Record<string, { text: string; color: string }> = {
  HIGH: { text: '高风险', color: 'error' },
  CRITICAL: { text: '紧急', color: 'red' },
  MEDIUM: { text: '中风险', color: 'warning' },
  LOW: { text: '低风险', color: 'success' },
};

const DiagnosisList: React.FC = () => {
  const [list, setList] = useState<FaultCaseDiagnosis[]>([]);
  const [loading, setLoading] = useState(false);
  const [statusFilter, setStatusFilter] = useState<string | undefined>(undefined);
  const [searchText, setSearchText] = useState('');
  const navigate = useNavigate();

  const loadList = async () => {
    setLoading(true);
    try {
      const params: Record<string, string | undefined> = {};
      if (statusFilter) params.status = statusFilter;
      const res = await faultCaseApi.list(params);
      const cases = Array.isArray(res) ? res : [];
      // 只展示有诊断信息的故障案例
      setList(cases.map((fc: any) => ({
        id: fc.id,
        title: fc.title,
        description: fc.description,
        status: fc.status,
        riskLevel: fc.riskLevel,
        diagnosisConfidence: fc.diagnosisConfidence,
        diagnosisExplanation: fc.diagnosisExplanation,
        sopProgress: fc.sopProgress,
        equipmentId: fc.equipmentId,
        createdAt: fc.createdAt,
      })));
    } catch (error) {
      message.error('加载诊断列表失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadList();
  }, [statusFilter]);

  const filteredList = searchText
    ? list.filter(item =>
        item.title.toLowerCase().includes(searchText.toLowerCase()) ||
        (item.description || '').toLowerCase().includes(searchText.toLowerCase())
      )
    : list;

  const columns = [
    {
      title: '故障标题',
      dataIndex: 'title',
      key: 'title',
      width: 240,
      render: (text: string, record: FaultCaseDiagnosis) => (
        <div>
          <div style={{ fontWeight: 500, color: 'var(--text-primary)' }}>{text}</div>
          {record.description && (
            <div style={{ fontSize: 12, color: 'var(--text-tertiary)', marginTop: 2, maxWidth: 300, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {record.description}
            </div>
          )}
        </div>
      ),
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 120,
      render: (status: string) => {
        const sl = statusLabels[status] || { text: status, color: 'default' };
        return <Tag color={sl.color}>{sl.text}</Tag>;
      },
    },
    {
      title: '风险等级',
      dataIndex: 'riskLevel',
      key: 'riskLevel',
      width: 100,
      render: (risk: string) => {
        const rl = riskLabels[risk] || { text: risk, color: 'default' };
        return <Tag color={rl.color}>{rl.text}</Tag>;
      },
    },
    {
      title: '诊断置信度',
      dataIndex: 'diagnosisConfidence',
      key: 'diagnosisConfidence',
      width: 120,
      render: (val: number | null) => {
        if (val == null) return <span style={{ color: 'var(--text-tertiary)' }}>-</span>;
        const pct = Math.round(val * 100);
        const color = pct >= 80 ? '#52c41a' : pct >= 50 ? '#faad14' : '#ff4d4f';
        return <span style={{ color, fontWeight: 500 }}>{pct}%</span>;
      },
    },
    {
      title: 'SOP进度',
      dataIndex: 'sopProgress',
      key: 'sopProgress',
      width: 100,
      render: (val: number | null) => {
        if (val == null || val === 0) return <span style={{ color: 'var(--text-tertiary)' }}>-</span>;
        return <span>{val}%</span>;
      },
    },
    {
      title: '创建时间',
      dataIndex: 'createdAt',
      key: 'createdAt',
      width: 170,
      render: (val: string) => val ? new Date(val).toLocaleString('zh-CN') : '-',
    },
    {
      title: '操作',
      key: 'action',
      width: 160,
      render: (_: any, record: FaultCaseDiagnosis) => (
        <Space size="small">
          <Button type="link" size="small" icon={<EyeOutlined />} onClick={() => navigate(`/fault-command-center`)}>
            指挥台
          </Button>
          <Button type="link" size="small" onClick={() => navigate(`/diagnosis/${record.id}`)}>
            诊断详情
          </Button>
        </Space>
      ),
    },
  ];

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <h2>故障诊断中心</h2>
        <p className={styles.subtitle}>由故障案例触发的智能诊断结果</p>
      </div>

      <div className={styles.filterBar}>
        <Input
          placeholder="搜索故障标题或描述..."
          prefix={<SearchOutlined />}
          style={{ width: 280 }}
          value={searchText}
          onChange={e => setSearchText(e.target.value)}
          allowClear
        />
        <Select
          placeholder="状态筛选"
          style={{ width: 140 }}
          allowClear
          value={statusFilter}
          onChange={val => setStatusFilter(val)}
        >
          <Select.Option value="PENDING_DIAGNOSIS">待诊断</Select.Option>
          <Select.Option value="IN_PROGRESS">处理中</Select.Option>
          <Select.Option value="TO_VERIFY">待验证</Select.Option>
          <Select.Option value="CLOSED">已闭环</Select.Option>
        </Select>
      </div>

      <Table
        columns={columns}
        dataSource={filteredList}
        loading={loading}
        rowKey="id"
        pagination={{ pageSize: 15, showSizeChanger: false }}
      />
    </div>
  );
};

export default DiagnosisList;
