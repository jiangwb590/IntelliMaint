import React, { useState, useEffect } from 'react'
import { Card, Table, Tag, Button, Space, message } from 'antd'
import { inspectionApi, recordStatusLabels, type RecordSummary } from '@/services/inspectionApi'
import styles from './InspectionRecordList.module.css'

const InspectionRecordList: React.FC = () => {
  const [records, setRecords] = useState<RecordSummary[]>([])
  const [loading, setLoading] = useState(true)

  const fetchRecords = async () => {
    try {
      setLoading(true)
      const data = await inspectionApi.getInspectionRecords()
      setRecords(Array.isArray(data) ? data : [])
    } catch {
      message.error('加载巡检记录失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { fetchRecords() }, [])

  const columns = [
    { title: '路线名称', dataIndex: 'routeName', key: 'routeName' },
    { title: '巡检人', dataIndex: 'inspectorName', key: 'inspectorName' },
    { title: '状态', dataIndex: 'status', key: 'status',
      render: (v: string) => {
        const colorMap: Record<string, string> = { IN_PROGRESS: 'processing', COMPLETED: 'success', ABORTED: 'warning' }
        return <Tag color={colorMap[v]}>{recordStatusLabels[v] || v}</Tag>
      }
    },
    { title: '进度', key: 'progress',
      render: (_: unknown, record: RecordSummary) =>
        record.totalCheckpoints ? `${record.completedCheckpoints}/${record.totalCheckpoints}` : '-'
    },
    { title: '异常数', dataIndex: 'abnormalCount', key: 'abnormalCount',
      render: (v: number) => v > 0 ? <Tag color="error">{v}</Tag> : v
    },
    { title: '开始时间', dataIndex: 'startedAt', key: 'startedAt' },
    { title: '操作', key: 'action',
      render: (_: unknown, record: RecordSummary) => (
        <Button type="link" size="small" href={`/inspection/records/${record.id}`}>
          详情
        </Button>
      )
    },
  ]

  return (
    <div className={styles.container}>
      <Card title="巡检记录">
        <Table dataSource={records} columns={columns} rowKey="id" loading={loading} />
      </Card>
    </div>
  )
}

export default InspectionRecordList
