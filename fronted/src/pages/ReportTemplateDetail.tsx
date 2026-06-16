import { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { Card, Tag, Spin, Descriptions, Button, message, Popconfirm } from 'antd'
import { ArrowLeftOutlined, DeleteOutlined, EditOutlined } from '@ant-design/icons'
import { reportApi, categoryLabels, formatLabels, type TemplateDetail } from '../services/reportApi'
import styles from './ReportTemplateDetail.module.css'

export default function ReportTemplateDetail() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [detail, setDetail] = useState<TemplateDetail | null>(null)

  useEffect(() => {
    if (!id) return
    setLoading(true)
    reportApi.getTemplateDetail(id)
      .then(data => setDetail(data))
      .catch(() => message.error('获取报表模板详情失败'))
      .finally(() => setLoading(false))
  }, [id])

  const handleDelete = () => {
    if (!detail) return
    reportApi.deleteTemplate(detail.id)
      .then(() => {
        message.success('删除成功')
        navigate('/report/templates')
      })
      .catch(() => message.error('删除失败'))
  }

  if (loading) {
    return <div className={styles.loading}><Spin size="large" /></div>
  }

  if (!detail) {
    return <div className={styles.container}><Card><p>未找到报表模板</p></Card></div>
  }

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div className={styles.headerLeft}>
          <span className={styles.backBtn} onClick={() => navigate('/report/templates')}>
            <ArrowLeftOutlined /> 返回
          </span>
          <h2 className={styles.title}>{detail.name}</h2>
          {detail.isSystem && <Tag color="blue">系统模板</Tag>}
          {detail.category && <Tag>{categoryLabels[detail.category] || detail.category}</Tag>}
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <Popconfirm title="确认删除此模板？" onConfirm={handleDelete}>
            <Button danger icon={<DeleteOutlined />}>删除</Button>
          </Popconfirm>
        </div>
      </div>

      <Card style={{ marginBottom: 24 }}>
        <Descriptions column={3}>
          <Descriptions.Item label="模板编码">{detail.templateCode}</Descriptions.Item>
          <Descriptions.Item label="输出格式">{detail.format ? formatLabels[detail.format] || detail.format : '-'}</Descriptions.Item>
          <Descriptions.Item label="数据源">{detail.dataSource || '-'}</Descriptions.Item>
          <Descriptions.Item label="创建时间">{detail.createdAt || '-'}</Descriptions.Item>
          <Descriptions.Item label="更新时间">{detail.updatedAt || '-'}</Descriptions.Item>
        </Descriptions>
        {detail.description && (
          <div style={{ marginTop: 12, color: 'var(--text-secondary)', fontSize: 14 }}>
            {detail.description}
          </div>
        )}
      </Card>

      <Card style={{ marginBottom: 24 }}>
        <h3 className={styles.sectionTitle}>参数定义</h3>
        {detail.parametersSchema && Object.keys(detail.parametersSchema).length > 0 ? (
          <pre className={styles.jsonPreview}>
            {JSON.stringify(detail.parametersSchema, null, 2)}
          </pre>
        ) : (
          <div className={styles.emptyHint}>暂无参数定义</div>
        )}
      </Card>

      <Card>
        <h3 className={styles.sectionTitle}>布局配置</h3>
        {detail.layoutConfig && Object.keys(detail.layoutConfig).length > 0 ? (
          <pre className={styles.jsonPreview}>
            {JSON.stringify(detail.layoutConfig, null, 2)}
          </pre>
        ) : (
          <div className={styles.emptyHint}>暂无布局配置</div>
        )}
      </Card>
    </div>
  )
}
