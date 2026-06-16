import React, { useState, useEffect } from 'react'
import { Card, Table, Tag, Button, Space, Modal, Form, Input, Select, message } from 'antd'
import { PlusOutlined, EditOutlined, DeleteOutlined } from '@ant-design/icons'
import {
  reportApi, categoryLabels, formatLabels,
  type TemplateSummary, type CreateTemplateRequest
} from '@/services/reportApi'
import styles from './ReportTemplateList.module.css'

const ReportTemplateList: React.FC = () => {
  const [templates, setTemplates] = useState<TemplateSummary[]>([])
  const [loading, setLoading] = useState(true)
  const [createVisible, setCreateVisible] = useState(false)
  const [categoryFilter, setCategoryFilter] = useState<string | undefined>()
  const [form] = Form.useForm()

  const fetchTemplates = async () => {
    try {
      setLoading(true)
      const data = await reportApi.getTemplates(categoryFilter)
      setTemplates(Array.isArray(data) ? data : [])
    } catch {
      message.error('加载报表模板失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { fetchTemplates() }, [categoryFilter])

  const handleCreate = async () => {
    try {
      const values = await form.validateFields()
      const req: CreateTemplateRequest = {
        name: values.name,
        templateCode: values.templateCode,
        category: values.category,
        description: values.description,
        dataSource: values.dataSource,
        format: values.format || 'PDF',
      }
      await reportApi.createTemplate(req)
      message.success('模板创建成功')
      setCreateVisible(false)
      form.resetFields()
      fetchTemplates()
    } catch {
      // validation error
    }
  }

  const handleDelete = async (id: string) => {
    Modal.confirm({
      title: '确认删除',
      content: '确定要删除该报表模板吗？此操作不可恢复。',
      onOk: async () => {
        try {
          await reportApi.deleteTemplate(id)
          message.success('删除成功')
          fetchTemplates()
        } catch {
          message.error('删除失败')
        }
      },
    })
  }

  const columns = [
    { title: '模板名称', dataIndex: 'name', key: 'name' },
    { title: '模板编码', dataIndex: 'templateCode', key: 'templateCode' },
    {
      title: '分类', dataIndex: 'category', key: 'category',
      render: (v: string) => categoryLabels[v] ? <Tag>{categoryLabels[v]}</Tag> : v,
    },
    { title: '数据源', dataIndex: 'dataSource', key: 'dataSource' },
    {
      title: '格式', dataIndex: 'format', key: 'format',
      render: (v: string) => formatLabels[v] || v,
    },
    {
      title: '系统模板', dataIndex: 'isSystem', key: 'isSystem',
      render: (v: boolean) => v ? <Tag color="blue">系统</Tag> : <Tag>自定义</Tag>,
    },
    { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt' },
    {
      title: '操作', key: 'action',
      render: (_: unknown, record: TemplateSummary) => (
        <Space>
          <Button type="link" size="small" href={`/report/generator?templateId=${record.id}`}>
            生成报表
          </Button>
          {!record.isSystem && (
            <>
              <Button type="link" size="small" icon={<EditOutlined />}
                      href={`/report/templates/${record.id}`} />
              <Button type="link" size="small" danger icon={<DeleteOutlined />}
                      onClick={() => handleDelete(record.id)} />
            </>
          )}
        </Space>
      ),
    },
  ]

  return (
    <div className={styles.container}>
      <Card title="报表模板管理" extra={
        <Space>
          <Select
            placeholder="筛选分类"
            allowClear
            style={{ width: 140 }}
            value={categoryFilter}
            onChange={setCategoryFilter}
            options={Object.entries(categoryLabels).map(([k, v]) => ({ value: k, label: v }))}
          />
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateVisible(true)}>
            新建模板
          </Button>
        </Space>
      }>
        <Table dataSource={templates} columns={columns} rowKey="id" loading={loading} />
      </Card>

      <Modal title="新建报表模板" open={createVisible} onOk={handleCreate}
             onCancel={() => { setCreateVisible(false); form.resetFields() }}
             width={600}>
        <Form form={form} layout="vertical">
          <Form.Item name="name" label="模板名称" rules={[{ required: true, message: '请输入模板名称' }]}>
            <Input />
          </Form.Item>
          <Form.Item name="templateCode" label="模板编码" rules={[{ required: true, message: '请输入模板编码' }]}>
            <Input placeholder="如: MAINTENANCE_MONTHLY" />
          </Form.Item>
          <Form.Item name="category" label="分类">
            <Select options={Object.entries(categoryLabels).map(([k, v]) => ({ value: k, label: v }))} />
          </Form.Item>
          <Form.Item name="dataSource" label="数据源">
            <Select options={[
              { value: 'MAINTENANCE_WORKORDER', label: '维保工单' },
              { value: 'INSPECTION_RECORD', label: '巡检记录' },
              { value: 'FAULT_CASE', label: '故障案例' },
              { value: 'EQUIPMENT_STATUS', label: '设备状态' },
              { value: 'COMPLIANCE_AUDIT', label: '合规审计' },
              { value: 'PERFORMANCE_KPI', label: '绩效指标' },
            ]} />
          </Form.Item>
          <Form.Item name="format" label="输出格式" initialValue="PDF">
            <Select options={Object.entries(formatLabels).map(([k, v]) => ({ value: k, label: v }))} />
          </Form.Item>
          <Form.Item name="description" label="描述">
            <Input.TextArea rows={3} />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}

export default ReportTemplateList
