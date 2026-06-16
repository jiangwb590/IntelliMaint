import React, { useState, useEffect } from 'react'
import { useParams } from 'react-router-dom'
import {
  Card,
  Button,
  Table,
  Tag,
  Modal,
  Form,
  Input,
  message,
  Typography,
  Alert,
  Empty,
} from 'antd'
import {
  PlusOutlined,
  CopyOutlined,
  DeleteOutlined,
  KeyOutlined,
  ExclamationCircleOutlined,
} from '@ant-design/icons'
import type { ApiKey } from '@/types'
import { appApi } from '@/services/appApi'
import styles from './ApiKeys.module.css'

const { Title, Text, Paragraph } = Typography

const ApiKeys: React.FC = () => {
  const { id } = useParams<{ id: string }>()
  const [apiKeys, setApiKeys] = useState<ApiKey[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false)
  const [newKey, setNewKey] = useState<ApiKey | null>(null)
  const [form] = Form.useForm()

  const appId = id || 'default-app-id'

  const fetchApiKeys = async () => {
    setLoading(true)
    setError(null)
    try {
      const response = await appApi.getApiKeys(appId)
      setApiKeys(response)
    } catch (err: any) {
      const msg = err?.message || '获取API密钥列表失败'
      setError(msg)
      setApiKeys([])
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    fetchApiKeys()
  }, [appId])

  const handleCreate = async (values: { name: string }) => {
    try {
      const response = await appApi.createApiKey(appId, values)
      setNewKey(response)
      setIsCreateModalOpen(false)
      form.resetFields()
      fetchApiKeys()
    } catch (err: any) {
      message.error(err?.message || '创建API密钥失败')
    }
  }

  const handleRevoke = async (keyId: string) => {
    Modal.confirm({
      title: '撤销API Key',
      icon: <ExclamationCircleOutlined />,
      content: '撤销后该API Key将立即失效，是否继续？',
      okText: '撤销',
      okType: 'danger',
      onOk: async () => {
        try {
          await appApi.revokeApiKey(appId, keyId)
          message.success('API Key已撤销')
          fetchApiKeys()
        } catch (err: any) {
          message.error(err?.message || '撤销API Key失败')
        }
      },
    })
  }

  const handleDelete = async (keyId: string) => {
    Modal.confirm({
      title: '删除API Key',
      icon: <ExclamationCircleOutlined />,
      content: '删除后无法恢复，是否继续？',
      okText: '删除',
      okType: 'danger',
      onOk: async () => {
        try {
          await appApi.deleteApiKey(appId, keyId)
          message.success('API Key已删除')
          fetchApiKeys()
        } catch (err: any) {
          message.error(err?.message || '删除API Key失败')
        }
      },
    })
  }

  const copyToClipboard = (text: string) => {
    navigator.clipboard.writeText(text)
    message.success('已复制到剪贴板')
  }

  const columns = [
    {
      title: '名称',
      dataIndex: 'name',
      key: 'name',
    },
    {
      title: 'API Key',
      dataIndex: 'key',
      key: 'key',
      render: (key: string) => (
        <div className={styles.keyCell}>
          <Text code className={styles.keyText}>{key.substring(0, 8)}...{key.substring(-4)}</Text>
          <Button
            type="text"
            size="small"
            icon={<CopyOutlined />}
            onClick={() => copyToClipboard(key)}
          />
        </div>
      ),
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      render: (status: string) => (
        <Tag color={status === 'active' ? 'green' : 'red'}>
          {status === 'active' ? '有效' : '已撤销'}
        </Tag>
      ),
    },
    {
      title: '创建时间',
      dataIndex: 'createdAt',
      key: 'createdAt',
      render: (date: string) => new Date(date).toLocaleDateString(),
    },
    {
      title: '最后使用',
      dataIndex: 'lastUsedAt',
      key: 'lastUsedAt',
      render: (date?: string) => date ? new Date(date).toLocaleDateString() : '从未使用',
    },
    {
      title: '操作',
      key: 'action',
      render: (_: any, record: ApiKey) => (
        <div className={styles.actionCell}>
          {record.status === 'active' && (
            <Button
              type="text"
              size="small"
              danger
              onClick={() => handleRevoke(record.id)}
            >
              撤销
            </Button>
          )}
          <Button
            type="text"
            size="small"
            danger
            icon={<DeleteOutlined />}
            onClick={() => handleDelete(record.id)}
          />
        </div>
      ),
    },
  ]

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <Title level={4}>API密钥管理</Title>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          onClick={() => setIsCreateModalOpen(true)}
        >
          新建密钥
        </Button>
      </div>

      <Alert
        message="API Key 使用说明"
        description={
          <div>
            <p>1. API Key 用于访问 OpenAI 兼容 API 接口</p>
            <p>2. 请妥善保管您的 API Key，不要在客户端代码中暴露</p>
            <p>3. 如需更换密钥，请创建新密钥后撤销旧密钥</p>
          </div>
        }
        type="info"
        showIcon
        className={styles.alert}
      />

      {error && (
        <Alert
          message={error}
          type="error"
          showIcon
          closable
          onClose={() => setError(null)}
          style={{ marginBottom: 16 }}
        />
      )}

      <Card className={styles.card}>
        <Table
          columns={columns}
          dataSource={apiKeys}
          rowKey="id"
          loading={loading}
          pagination={false}
        />
        {apiKeys.length === 0 && !loading && !error && (
          <Empty description="暂无API密钥" />
        )}
      </Card>

      {/* 新建密钥弹窗 */}
      <Modal
        title="新建API密钥"
        open={isCreateModalOpen}
        onCancel={() => {
          setIsCreateModalOpen(false)
          form.resetFields()
        }}
        footer={null}
      >
        <Form form={form} layout="vertical" onFinish={handleCreate}>
          <Form.Item
            name="name"
            label="密钥名称"
            rules={[{ required: true, message: '请输入密钥名称' }]}
          >
            <Input placeholder="例如：生产环境、测试环境" />
          </Form.Item>
          <Form.Item className={styles.modalFooter}>
            <Button onClick={() => setIsCreateModalOpen(false)} style={{ marginRight: 8 }}>
              取消
            </Button>
            <Button type="primary" htmlType="submit">
              创建
            </Button>
          </Form.Item>
        </Form>
      </Modal>

      {/* 显示新创建的密钥 */}
      <Modal
        title={
          <div className={styles.newKeyTitle}>
            <KeyOutlined /> 请保存您的 API Key
          </div>
        }
        open={!!newKey}
        onCancel={() => setNewKey(null)}
        footer={
          <Button type="primary" onClick={() => setNewKey(null)}>
            我已保存
          </Button>
        }
        closable={false}
        maskClosable={false}
      >
        <Alert
          message="此密钥只显示一次，请立即复制保存"
          type="warning"
          showIcon
          className={styles.newKeyAlert}
        />
        <div className={styles.newKeyBox}>
          <Text copyable className={styles.newKeyText}>
            {newKey?.key}
          </Text>
        </div>
      </Modal>
    </div>
  )
}

export default ApiKeys
