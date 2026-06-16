import React, { useEffect, useState } from 'react';
import { Tag, Button, Table, Badge, Space, Spin } from 'antd';
import { RightOutlined, DownOutlined, CheckCircleOutlined } from '@ant-design/icons';
import { AlertGroup, AlertGroupDetail, AlertRecord, alertApi, ALERT_LEVEL_LABELS, ALERT_LEVEL_COLORS } from '@/services/predictionApi';
import styles from './AlertGroupCard.module.css';

interface AlertGroupCardProps {
  group: AlertGroup;
  onResolve?: (groupId: string) => void;
}

const AlertGroupCard: React.FC<AlertGroupCardProps> = ({ group, onResolve }) => {
  const [expanded, setExpanded] = useState(false);
  const [detail, setDetail] = useState<AlertGroupDetail | null>(null);
  const [loading, setLoading] = useState(false);

  const loadDetail = async () => {
    if (detail) return;
    setLoading(true);
    try {
      const res = await alertApi.getAlertGroupDetail(group.id);
      setDetail(res as unknown as AlertGroupDetail);
    } catch (e) {
      console.error('加载告警组详情失败:', e);
    } finally {
      setLoading(false);
    }
  };

  const handleExpand = () => {
    if (!expanded) {
      loadDetail();
    }
    setExpanded(!expanded);
  };

  const getLevelTag = (level: string) => (
    <Tag color={ALERT_LEVEL_COLORS[level] || '#8c8c8c'}>
      {ALERT_LEVEL_LABELS[level] || level}
    </Tag>
  );

  const alertColumns = [
    {
      title: '级别',
      dataIndex: 'alertLevel',
      key: 'alertLevel',
      width: 80,
      render: (level: string) => getLevelTag(level),
    },
    {
      title: '标题',
      dataIndex: 'title',
      key: 'title',
      ellipsis: true,
    },
    {
      title: '时间',
      dataIndex: 'createdAt',
      key: 'createdAt',
      width: 160,
      render: (t: string) => new Date(t).toLocaleString('zh-CN'),
    },
    {
      title: '状态',
      key: 'status',
      width: 100,
      render: (_: any, record: AlertRecord) => (
        record.suppressed
          ? <Badge status="default" text="已抑制" />
          : record.acknowledged
            ? <Badge status="success" text="已确认" />
            : <Badge status="warning" text="待处理" />
      ),
    },
  ];

  return (
    <div className={styles.groupCard}>
      <div className={styles.header}>
        <div className={styles.headerLeft}>
          <Button type="text" size="small" onClick={handleExpand}>
            {expanded ? <DownOutlined /> : <RightOutlined />}
          </Button>
          {getLevelTag(group.highestLevel)}
          <span>告警组 ({group.alertCount} 条)</span>
        </div>
        <Space>
          {group.resolved ? (
            <Tag icon={<CheckCircleOutlined />} color="success">已处理</Tag>
          ) : (
            <Button
              size="small"
              type="primary"
              onClick={() => onResolve?.(group.id)}
            >
              标记处理
            </Button>
          )}
        </Space>
      </div>

      <div className={styles.meta}>
        <span>时间窗口: {group.timeWindowStart ? new Date(group.timeWindowStart).toLocaleString('zh-CN') : '-'}</span>
        <span>~</span>
        <span>{group.timeWindowEnd ? new Date(group.timeWindowEnd).toLocaleString('zh-CN') : '-'}</span>
      </div>

      {group.summary && (
        <div className={styles.summary}>{group.summary}</div>
      )}

      {expanded && (
        <div className={styles.alertList}>
          <Spin spinning={loading}>
            {detail?.alerts && (
              <Table
                dataSource={detail.alerts}
                columns={alertColumns}
                rowKey="id"
                size="small"
                pagination={false}
              />
            )}
          </Spin>
        </div>
      )}
    </div>
  );
};

export default AlertGroupCard;
