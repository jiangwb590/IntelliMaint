import React, { useState, useEffect } from 'react'
import { Card, Table, Tag, Button, Space, Modal, Form, Input, DatePicker, message, Progress } from 'antd'
import { PlusOutlined, PlayCircleOutlined } from '@ant-design/icons'
import {
  complianceApi, auditStatusLabels, auditStatusColors,
  type AuditSummary
} from '@/services/complianceApi'
import styles from './ComplianceAuditList.module.css'

const ComplianceAuditList: React.FC = () => {
  const [audits, setAudits] = useState<AuditSummary[]>([])
  const [loading, setLoading] = useState(true)
  const [createVisible, setCreateVisible] = useState(false)
  const [form] = Form.useForm()

  const fetchAudits = async () => {
    try {
      setLoading(true)
      const data = await complianceApi.getAudits()
      setAudits(Array.isArray(data) ? data : [])
    } catch {
      message.error('加载审计列表失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { fetchAudits() }, [])

  const handleCreate = async () => {
    try {
      const values = await form.validateFields()
      await complianceApi.createAudit({
        auditName: values.auditName,
        auditDate: values.auditDate?.format('YYYY-MM-DD'),
        auditorName: values.auditorName,
      })
      message.success('创建审计成功')
      setCreateVisible(false)
      form.resetFields()
      fetchAudits()
    } catch {
      // validation error
    }
  }

  const handleStart = async (id: string) => {
    Modal.confirm({
      title: '开始审计',
      content: '将为所有ISO 55001条款创建评估记录，确定开始？',
      onOk: async () => {
        try {
          await complianceApi.startAudit(id)
          message.success('审计已开始')
          fetchAudits()
        } catch {
          message.error('启动审计失败')
        }
      },
    })
  }

  const columns = [
    { title: '审计名称', dataIndex: 'auditName', key: 'auditName', ellipsis: true },
    {
      title: '状态', dataIndex: 'status', key: 'status',
      render: (v: string) => <Tag color={auditStatusColors[v]}>{auditStatusLabels[v] || v}</Tag>,
    },
    { title: '审计日期', dataIndex: 'auditDate', key: 'auditDate' },
    { title: '审计员', dataIndex: 'auditorName', key: 'auditorName' },
    {
      title: '合规评分', dataIndex: 'overallScore', key: 'overallScore',
      render: (v: number) => v != null ? <Progress percent={v} size="small" status={v >= 80 ? 'success' : v >= 60 ? 'normal' : 'exception'} /> : '-',
    },
    {
      title: '合规/部分/不合规/未评',
      key: 'stats',
      render: (_: unknown, record: AuditSummary) => (
        <Space size={4}>
          <Tag color="green">{record.compliantClauses || 0}</Tag>
          <Tag color="orange">{record.partialClauses || 0}</Tag>
          <Tag color="red">{record.nonCompliantClauses || 0}</Tag>
          <Tag>{record.notAssessedClauses || 0}</Tag>
        </Space>
      ),
    },
    {
      title: '操作', key: 'action',
      render: (_: unknown, record: AuditSummary) => (
        <Space>
          {record.status === 'PLANNED' && (
            <Button type="link" size="small" icon={<PlayCircleOutlined />}
                    onClick={() => handleStart(record.id)}>
              开始
            </Button>
          )}
          <Button type="link" size="small" href={`/compliance/audits/${record.id}`}>
            {record.status === 'IN_PROGRESS' ? '评估' : '详情'}
          </Button>
        </Space>
      ),
    },
  ]

  return (
    <div className={styles.container}>
      <Card title="ISO 55001 合规审计" extra={
        <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateVisible(true)}>
          新建审计
        </Button>
      }>
        <Table dataSource={audits} columns={columns} rowKey="id" loading={loading} />
      </Card>

      <Modal title="新建合规审计" open={createVisible} onOk={handleCreate}
             onCancel={() => { setCreateVisible(false); form.resetFields() }}>
        <Form form={form} layout="vertical">
          <Form.Item name="auditName" label="审计名称" rules={[{ required: true, message: '请输入审计名称' }]}>
            <Input placeholder="如: 2026年度ISO 55001合规审计" />
          </Form.Item>
          <Form.Item name="auditDate" label="审计日期">
            <DatePicker style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="auditorName" label="审计员">
            <Input />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}

export default ComplianceAuditList
