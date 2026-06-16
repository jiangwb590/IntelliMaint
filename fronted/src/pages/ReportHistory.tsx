import React, { useState, useEffect } from 'react'
import { Card, Table, Tag, Button, Space, Select, message, Modal } from 'antd'
import { DownloadOutlined, DeleteOutlined, ReloadOutlined } from '@ant-design/icons'
import {
  reportApi, formatLabels, instanceStatusLabels, instanceStatusColors,
  type InstanceSummary
} from '@/services/reportApi'
import styles from './ReportHistory.module.css'

const ReportHistory: React.FC = () => {
  const [instances, setInstances] = useState<InstanceSummary[]>([])
  const [loading, setLoading] = useState(true)
  const [statusFilter, setStatusFilter] = useState<string | undefined>()

  const fetchInstances = async () => {
    try {
      setLoading(true)
      const data = await reportApi.getInstances({ status: statusFilter })
      setInstances(Array.isArray(data) ? data : [])
    } catch {
      message.error('加载报表历史失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { fetchInstances() }, [statusFilter])

  const handleDelete = async (id: string) => {
    Modal.confirm({
      title: '确认删除',
      content: '确定要删除该报表记录吗？',
      onOk: async () => {
        try {
          await reportApi.deleteInstance(id)
          message.success('删除成功')
          fetchInstances()
        } catch {
          message.error('删除失败')
        }
      },
    })
  }

  const columns = [
    { title: '报表标题', dataIndex: 'title', key: 'title', ellipsis: true },
    { title: '模板', dataIndex: 'templateName', key: 'templateName' },
    {
      title: '状态', dataIndex: 'status', key: 'status',
      render: (v: string) => (
        <Tag color={instanceStatusColors[v]}>{instanceStatusLabels[v] || v}</Tag>
      ),
    },
    {
      title: '格式', dataIndex: 'format', key: 'format',
      render: (v: string) => formatLabels[v] || v,
    },
    {
      title: '文件大小', dataIndex: 'fileSize', key: 'fileSize',
      render: (v: number) => v ? `${(v / 1024).toFixed(1)} KB` : '-',
    },
    {
      title: '生成耗时', dataIndex: 'generationTimeMs', key: 'generationTimeMs',
      render: (v: number) => v ? `${v}ms` : '-',
    },
    { title: '生成人', dataIndex: 'generatedByName', key: 'generatedByName' },
    { title: '生成时间', dataIndex: 'createdAt', key: 'createdAt' },
    {
      title: '操作', key: 'action',
      render: (_: unknown, record: InstanceSummary) => (
        <Space>
          {record.status === 'COMPLETED' && record.fileUrl && (
            <Button type="link" size="small" icon={<DownloadOutlined />}
                    href={record.fileUrl} target="_blank">
              下载
            </Button>
          )}
          {record.status === 'FAILED' && record.errorMessage && (
            <Button type="link" size="small" danger
                    onClick={() => Modal.error({ title: '错误详情', content: record.errorMessage })}>
              查看错误
            </Button>
          )}
          <Button type="link" size="small" danger icon={<DeleteOutlined />}
                  onClick={() => handleDelete(record.id)} />
        </Space>
      ),
    },
  ]

  return (
    <div className={styles.container}>
      <Card title="报表历史" extra={
        <Space>
          <Select
            placeholder="状态筛选"
            allowClear
            style={{ width: 120 }}
            value={statusFilter}
            onChange={setStatusFilter}
            options={Object.entries(instanceStatusLabels).map(([k, v]) => ({ value: k, label: v }))}
          />
          <Button icon={<ReloadOutlined />} onClick={fetchInstances}>刷新</Button>
        </Space>
      }>
        <Table dataSource={instances} columns={columns} rowKey="id" loading={loading}
               pagination={{ pageSize: 20, showTotal: (total) => `共 ${total} 条` }} />
      </Card>
    </div>
  )
}

export default ReportHistory
