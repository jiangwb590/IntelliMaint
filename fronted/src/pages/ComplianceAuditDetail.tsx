import React, { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { Card, Descriptions, Tag, Button, Table, Spin, Progress, Badge, message, Modal, Form, Input, Select, InputNumber } from 'antd'
import { ArrowLeftOutlined } from '@ant-design/icons'
import {
  complianceApi, auditStatusLabels, auditStatusColors,
  assessmentResultLabels, assessmentResultColors, categoryLabels,
  type AuditDetail, type AssessmentItem
} from '@/services/complianceApi'
import styles from './ComplianceAuditDetail.module.css'

export default function ComplianceAuditDetail() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [detail, setDetail] = useState<AuditDetail | null>(null)
  const [assessModalVisible, setAssessModalVisible] = useState(false)
  const [assessingItem, setAssessingItem] = useState<AssessmentItem | null>(null)
  const [form] = Form.useForm()

  const loadDetail = () => {
    if (!id) return
    setLoading(true)
    complianceApi.getAuditDetail(id)
      .then(data => setDetail(data))
      .catch(() => message.error('获取审计详情失败'))
      .finally(() => setLoading(false))
  }

  useEffect(() => { loadDetail() }, [id])

  const handleAssess = (item: AssessmentItem) => {
    setAssessingItem(item)
    form.setFieldsValue({ result: item.result, score: item.score, evidence: item.evidence, gap: item.gap, improvementAction: item.improvementAction })
    setAssessModalVisible(true)
  }

  const handleAssessSubmit = async () => {
    if (!id || !assessingItem) return
    try {
      const values = await form.validateFields()
      await complianceApi.assessClause(id, {
        clauseId: assessingItem.clauseId,
        result: values.result,
        score: values.score,
        evidence: values.evidence,
        gap: values.gap,
        improvementAction: values.improvementAction,
      })
      message.success('评估已保存')
      setAssessModalVisible(false)
      loadDetail()
    } catch { /* validation */ }
  }

  const handleComplete = async () => {
    if (!id) return
    Modal.confirm({
      title: '完成审计',
      content: '确认完成本次审计？完成后将不可修改评估结果。',
      onOk: async () => {
        try {
          await complianceApi.completeAudit(id)
          message.success('审计已完成')
          loadDetail()
        } catch { message.error('完成审计失败') }
      },
    })
  }

  if (loading) {
    return <div className={styles.loading}><Spin size="large" /></div>
  }

  if (!detail) {
    return <div className={styles.container}><Card><p>未找到审计记录</p></Card></div>
  }

  const columns = [
    { title: '条款', dataIndex: 'clauseNumber', key: 'clauseNumber', width: 80 },
    { title: '条款标题', dataIndex: 'clauseTitle', key: 'clauseTitle', ellipsis: true },
    {
      title: '分类', dataIndex: 'category', key: 'category', width: 100,
      render: (v: string) => categoryLabels[v] || v || '-',
    },
    {
      title: '结果', dataIndex: 'result', key: 'result', width: 100,
      render: (v: string) => <Tag color={assessmentResultColors[v]}>{assessmentResultLabels[v] || v || '未评估'}</Tag>,
    },
    {
      title: '得分', key: 'score', width: 80,
      render: (_: unknown, r: AssessmentItem) => r.score != null ? `${r.score}/${r.maxScore || '-'}` : '-',
    },
    {
      title: '操作', key: 'action', width: 80,
      render: (_: unknown, r: AssessmentItem) => (
        <Button type="link" size="small" onClick={() => handleAssess(r)}>
          {r.result === 'NOT_ASSESSED' ? '评估' : '编辑'}
        </Button>
      ),
    },
  ]

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div className={styles.headerLeft}>
          <span className={styles.backBtn} onClick={() => navigate('/compliance/audits')}>
            <ArrowLeftOutlined /> 返回
          </span>
          <h2 className={styles.title}>{detail.auditName}</h2>
          <Tag color={auditStatusColors[detail.status]}>{auditStatusLabels[detail.status]}</Tag>
        </div>
        {detail.status === 'IN_PROGRESS' && (
          <Button type="primary" onClick={handleComplete}>完成审计</Button>
        )}
      </div>

      <Card style={{ marginBottom: 16 }}>
        <Descriptions column={4}>
          <Descriptions.Item label="审计日期">{detail.auditDate || '-'}</Descriptions.Item>
          <Descriptions.Item label="审计员">{detail.auditorName || '-'}</Descriptions.Item>
          <Descriptions.Item label="总分">
            {detail.overallScore != null ? (
              <Progress percent={detail.overallScore} size="small" style={{ maxWidth: 120 }} status={detail.overallScore >= 80 ? 'success' : 'exception'} />
            ) : '-'}
          </Descriptions.Item>
          <Descriptions.Item label="条款统计">
            <span>
              <Tag color="green">{detail.compliantClauses || 0}合规</Tag>
              <Tag color="orange">{detail.partialClauses || 0}部分</Tag>
              <Tag color="red">{detail.nonCompliantClauses || 0}不合规</Tag>
              <Tag>{detail.notAssessedClauses || 0}未评</Tag>
            </span>
          </Descriptions.Item>
        </Descriptions>
        {detail.summary && (
          <div style={{ marginTop: 12, color: 'var(--text-secondary)', fontSize: 14 }}>{detail.summary}</div>
        )}
      </Card>

      <Card title="条款评估">
        <Table
          dataSource={detail.assessments || []}
          columns={columns}
          rowKey="id"
          size="small"
          pagination={false}
        />
      </Card>

      <Modal
        title={`评估条款 ${assessingItem?.clauseNumber || ''}`}
        open={assessModalVisible}
        onOk={handleAssessSubmit}
        onCancel={() => setAssessModalVisible(false)}
        width={600}
      >
        <div style={{ marginBottom: 12, fontWeight: 500 }}>{assessingItem?.clauseTitle}</div>
        <Form form={form} layout="vertical">
          <Form.Item name="result" label="评估结果" rules={[{ required: true, message: '请选择评估结果' }]}>
            <Select options={Object.entries(assessmentResultLabels).map(([k, v]) => ({ value: k, label: v }))} />
          </Form.Item>
          <Form.Item name="score" label="得分">
            <InputNumber min={0} max={assessingItem?.maxScore || 100} style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="evidence" label="证据">
            <Input.TextArea rows={2} />
          </Form.Item>
          <Form.Item name="gap" label="差距描述">
            <Input.TextArea rows={2} />
          </Form.Item>
          <Form.Item name="improvementAction" label="改进措施">
            <Input.TextArea rows={2} />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}
