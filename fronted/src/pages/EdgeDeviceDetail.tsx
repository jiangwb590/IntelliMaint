import React, { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { Card, Descriptions, Tag, Button, Table, Spin, Badge, message } from 'antd'
import { ArrowLeftOutlined, ReloadOutlined } from '@ant-design/icons'
import { edgeApi, deviceTypeLabels, deviceStatusLabels, deviceStatusColors, type DeviceDetail, type DataStreamItem } from '@/services/edgeApi'
import styles from './EdgeDeviceDetail.module.css'

export default function EdgeDeviceDetail() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [detail, setDetail] = useState<DeviceDetail | null>(null)

  useEffect(() => {
    if (!id) return
    setLoading(true)
    edgeApi.getDeviceDetail(id)
      .then(data => setDetail(data))
      .catch(() => message.error('获取边缘设备详情失败'))
      .finally(() => setLoading(false))
  }, [id])

  if (loading) {
    return <div className={styles.loading}><Spin size="large" /></div>
  }

  if (!detail) {
    return <div className={styles.container}><Card><p>未找到设备</p></Card></div>
  }

  const streamColumns = [
    { title: '名称', dataIndex: 'name', key: 'name' },
    { title: '编码', dataIndex: 'streamCode', key: 'streamCode' },
    { title: '数据类型', dataIndex: 'dataType', key: 'dataType' },
    { title: '单位', dataIndex: 'unitOfMeasure', key: 'unitOfMeasure' },
    { title: '采样间隔(ms)', dataIndex: 'samplingIntervalMs', key: 'samplingIntervalMs' },
    {
      title: '最新值', key: 'lastValue',
      render: (_: unknown, r: DataStreamItem) => r.lastValue != null ? `${r.lastValue}` : '-',
    },
    { title: '更新时间', dataIndex: 'lastValueAt', key: 'lastValueAt' },
    {
      title: '状态', key: 'isEnabled',
      render: (_: unknown, r: DataStreamItem) => <Badge status={r.isEnabled ? 'success' : 'default'} text={r.isEnabled ? '启用' : '禁用'} />,
    },
  ]

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div className={styles.headerLeft}>
          <span className={styles.backBtn} onClick={() => navigate('/edge/devices')}>
            <ArrowLeftOutlined /> 返回
          </span>
          <h2 className={styles.title}>{detail.name}</h2>
          <Tag color={deviceStatusColors[detail.status]}>{deviceStatusLabels[detail.status] || detail.status}</Tag>
        </div>
        <Button icon={<ReloadOutlined />} onClick={() => { setLoading(true); edgeApi.getDeviceDetail(id!).then(d => setDetail(d)).finally(() => setLoading(false)) }}>
          刷新
        </Button>
      </div>

      <Card style={{ marginBottom: 16 }}>
        <Descriptions column={3}>
          <Descriptions.Item label="设备编码">{detail.deviceCode}</Descriptions.Item>
          <Descriptions.Item label="类型">{detail.type ? deviceTypeLabels[detail.type] || detail.type : '-'}</Descriptions.Item>
          <Descriptions.Item label="IP地址">{detail.ipAddress || '-'}</Descriptions.Item>
          <Descriptions.Item label="MAC地址">{detail.macAddress || '-'}</Descriptions.Item>
          <Descriptions.Item label="通信协议">{detail.protocol || '-'}</Descriptions.Item>
          <Descriptions.Item label="固件版本">{detail.firmwareVersion || '-'}</Descriptions.Item>
          <Descriptions.Item label="安装位置">{detail.location || '-'}</Descriptions.Item>
          <Descriptions.Item label="最后心跳">{detail.lastHeartbeatAt || '-'}</Descriptions.Item>
          <Descriptions.Item label="创建时间">{detail.createdAt || '-'}</Descriptions.Item>
        </Descriptions>
        {detail.description && (
          <div style={{ marginTop: 12, color: 'var(--text-secondary)', fontSize: 14 }}>{detail.description}</div>
        )}
      </Card>

      <Card title="数据流">
        <Table
          dataSource={detail.streams || []}
          columns={streamColumns}
          rowKey="id"
          size="small"
          pagination={false}
        />
        {(!detail.streams || detail.streams.length === 0) && (
          <div style={{ textAlign: 'center', padding: 32, color: 'var(--text-tertiary)' }}>暂无数据流</div>
        )}
      </Card>
    </div>
  )
}
