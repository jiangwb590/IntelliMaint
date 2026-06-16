import React, { useState, useEffect } from 'react'
import { Card, Form, Select, Input, Button, DatePicker, message, Spin, Space, Descriptions, Tag } from 'antd'
import { FileTextOutlined, DownloadOutlined } from '@ant-design/icons'
import { useSearchParams } from 'react-router-dom'
import {
  reportApi, categoryLabels, formatLabels, instanceStatusLabels, instanceStatusColors,
  type TemplateSummary, type InstanceDetail
} from '@/services/reportApi'
import styles from './ReportGenerator.module.css'

const { RangePicker } = DatePicker

const ReportGenerator: React.FC = () => {
  const [searchParams] = useSearchParams()
  const [templates, setTemplates] = useState<TemplateSummary[]>([])
  const [generating, setGenerating] = useState(false)
  const [result, setResult] = useState<InstanceDetail | null>(null)
  const [form] = Form.useForm()

  useEffect(() => {
    const fetchTemplates = async () => {
      try {
        const data = await reportApi.getTemplates()
        setTemplates(Array.isArray(data) ? data : [])
        // Auto-select template from URL
        const templateId = searchParams.get('templateId')
        if (templateId) {
          form.setFieldValue('templateId', templateId)
        }
      } catch {
        message.error('加载模板列表失败')
      }
    }
    fetchTemplates()
  }, [])

  const handleGenerate = async () => {
    try {
      const values = await form.validateFields()
      setGenerating(true)
      setResult(null)

      const params: Record<string, unknown> = {}
      if (values.dateRange) {
        params.dateFrom = values.dateRange[0]?.format('YYYY-MM-DD')
        params.dateTo = values.dateRange[1]?.format('YYYY-MM-DD')
      }
      if (values.equipmentId) params.equipmentId = values.equipmentId

      const data = await reportApi.generateReport({
        templateId: values.templateId,
        title: values.title,
        parameters: params,
        format: values.format,
      })
      setResult(data)
      if (data.status === 'COMPLETED') {
        message.success('报表生成成功')
      } else if (data.status === 'FAILED') {
        message.error('报表生成失败: ' + (data.errorMessage || '未知错误'))
      }
    } catch {
      // validation error
    } finally {
      setGenerating(false)
    }
  }

  const selectedTemplateId = Form.useWatch('templateId', form)
  const selectedTemplate = templates.find(t => t.id === selectedTemplateId)

  return (
    <div className={styles.container}>
      <Card title="报表生成器">
        <Form form={form} layout="vertical" style={{ maxWidth: 600 }}>
          <Form.Item name="templateId" label="选择模板" rules={[{ required: true, message: '请选择报表模板' }]}>
            <Select
              showSearch
              optionFilterProp="label"
              options={templates.map(t => ({
                value: t.id,
                label: `${t.name} (${categoryLabels[t.category || ''] || t.category || '未分类'})`,
              }))}
              placeholder="请选择报表模板"
            />
          </Form.Item>

          <Form.Item name="title" label="报表标题">
            <Input placeholder="留空则自动生成" />
          </Form.Item>

          <Form.Item name="format" label="输出格式" initialValue={selectedTemplate?.format || 'PDF'}>
            <Select options={Object.entries(formatLabels).map(([k, v]) => ({ value: k, label: v }))} />
          </Form.Item>

          <Form.Item name="dateRange" label="数据时间范围">
            <RangePicker style={{ width: '100%' }} />
          </Form.Item>

          <Form.Item name="equipmentId" label="设备ID (可选)">
            <Input placeholder="指定设备则只生成该设备相关数据" />
          </Form.Item>

          <Form.Item>
            <Button type="primary" icon={<FileTextOutlined />} loading={generating}
                    onClick={handleGenerate} size="large">
              生成报表
            </Button>
          </Form.Item>
        </Form>
      </Card>

      {generating && (
        <Card style={{ marginTop: 16 }}>
          <div style={{ textAlign: 'center', padding: '40px 0' }}>
            <Spin size="large" />
            <p style={{ marginTop: 16, color: '#666' }}>正在生成报表，请稍候...</p>
          </div>
        </Card>
      )}

      {result && !generating && (
        <Card title="生成结果" style={{ marginTop: 16 }}>
          <Descriptions column={2} bordered>
            <Descriptions.Item label="报表标题">{result.title}</Descriptions.Item>
            <Descriptions.Item label="模板">{result.templateName}</Descriptions.Item>
            <Descriptions.Item label="状态">
              <Tag color={instanceStatusColors[result.status]}>
                {instanceStatusLabels[result.status] || result.status}
              </Tag>
            </Descriptions.Item>
            <Descriptions.Item label="格式">{formatLabels[result.format || ''] || result.format}</Descriptions.Item>
            <Descriptions.Item label="生成耗时">
              {result.generationTimeMs ? `${result.generationTimeMs}ms` : '-'}
            </Descriptions.Item>
            <Descriptions.Item label="生成人">{result.generatedByName || '-'}</Descriptions.Item>
            {result.errorMessage && (
              <Descriptions.Item label="错误信息" span={2}>
                <span style={{ color: '#ff4d4f' }}>{result.errorMessage}</span>
              </Descriptions.Item>
            )}
          </Descriptions>

          {result.status === 'COMPLETED' && result.fileUrl && (
            <div style={{ marginTop: 16, textAlign: 'center' }}>
              <Space>
                <Button type="primary" icon={<DownloadOutlined />} href={result.fileUrl} target="_blank">
                  下载报表
                </Button>
                <Button onClick={() => { setResult(null); form.resetFields() }}>
                  继续生成
                </Button>
              </Space>
            </div>
          )}

          {result.status === 'FAILED' && (
            <div style={{ marginTop: 16, textAlign: 'center' }}>
              <Button type="primary" onClick={handleGenerate}>重新生成</Button>
            </div>
          )}
        </Card>
      )}
    </div>
  )
}

export default ReportGenerator
