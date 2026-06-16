import React, { useState, useEffect } from 'react'
import { Card, Typography, Form, Input, Button, Upload, Avatar, Tabs, message, Table, Space, Modal, Select, Switch, Tag, Popconfirm, Spin } from 'antd'
import { UserOutlined, UploadOutlined, LockOutlined, SaveOutlined, PlusOutlined, EditOutlined, DeleteOutlined, CheckOutlined, ApiOutlined } from '@ant-design/icons'
import { useAuthStore } from '@/store/authStore'
import styles from './Settings.module.css'
import * as llmConfigApi from '@/services/llmConfigApi'
import type { ColumnsType } from 'antd/es/table'

const { Title, Paragraph, Text } = Typography

const Settings: React.FC = () => {
  const { user, updateUser } = useAuthStore()
  const [activeTab, setActiveTab] = useState('profile')
  const [profileForm] = Form.useForm()
  const [passwordForm] = Form.useForm()
  const [loading, setLoading] = useState(false)

  // LLM 配置相关状态
  const [llmConfigs, setLlmConfigs] = useState<llmConfigApi.LlmConfig[]>([])
  const [providers, setProviders] = useState<llmConfigApi.ProviderInfo[]>([])
  const [llmLoading, setLlmLoading] = useState(false)
  const [configModalVisible, setConfigModalVisible] = useState(false)
  const [editingConfig, setEditingConfig] = useState<llmConfigApi.LlmConfig | null>(null)
  const [configForm] = Form.useForm()

  // 加载 LLM 配置
  useEffect(() => {
    if (activeTab === 'llm') {
      loadLlmConfigs()
      loadProviders()
    }
  }, [activeTab])

  const loadLlmConfigs = async () => {
    setLlmLoading(true)
    try {
      const configs = await llmConfigApi.listConfigs()
      setLlmConfigs(configs || [])
    } catch (error) {
      console.error('加载 LLM 配置失败:', error)
    } finally {
      setLlmLoading(false)
    }
  }

  const loadProviders = async () => {
    try {
      const providerList = await llmConfigApi.getSupportedProviders()
      setProviders(providerList || [])
    } catch (error) {
      console.error('加载提供商列表失败:', error)
    }
  }

  const handleProfileSubmit = async (values: any) => {
    setLoading(true)
    try {
      await updateUser(values)
      message.success('个人资料已更新')
    } catch (error) {
      message.error('更新失败')
    } finally {
      setLoading(false)
    }
  }

  const handlePasswordSubmit = async (values: any) => {
    setLoading(true)
    try {
      console.log('Change password:', values)
      message.success('密码已修改')
      passwordForm.resetFields()
    } catch (error) {
      message.error('修改失败')
    } finally {
      setLoading(false)
    }
  }

  const handleAvatarUpload = (file: File) => {
    console.log('Upload avatar:', file)
    return false
  }

  // LLM 配置操作
  const handleAddConfig = () => {
    setEditingConfig(null)
    configForm.resetFields()
    configForm.setFieldsValue({ enabled: true, isDefault: false })
    setConfigModalVisible(true)
  }

  const handleEditConfig = (record: llmConfigApi.LlmConfig) => {
    setEditingConfig(record)
    configForm.setFieldsValue({
      name: record.name,
      provider: record.provider,
      baseUrl: record.baseUrl,
      defaultModel: record.defaultModel,
      enabled: record.enabled,
      isDefault: record.isDefault,
      apiKey: '', // API Key 不回显
    })
    setConfigModalVisible(true)
  }

  const handleDeleteConfig = async (id: string) => {
    try {
      await llmConfigApi.deleteConfig(id)
      message.success('配置已删除')
      loadLlmConfigs()
    } catch (error) {
      message.error('删除失败')
    }
  }

  const handleSetDefault = async (id: string) => {
    try {
      await llmConfigApi.setDefaultConfig(id)
      message.success('已设为默认配置')
      loadLlmConfigs()
    } catch (error) {
      message.error('设置失败')
    }
  }

  const handleConfigSubmit = async (values: any) => {
    try {
      if (editingConfig) {
        await llmConfigApi.updateConfig(editingConfig.id, values)
        message.success('配置已更新')
      } else {
        await llmConfigApi.createConfig(values)
        message.success('配置已创建')
      }
      setConfigModalVisible(false)
      loadLlmConfigs()
    } catch (error) {
      message.error(editingConfig ? '更新失败' : '创建失败')
    }
  }

  // LLM 配置表格列定义
  const llmConfigColumns: ColumnsType<llmConfigApi.LlmConfig> = [
    {
      title: '配置名称',
      dataIndex: 'name',
      key: 'name',
      width: 150,
    },
    {
      title: '提供商',
      dataIndex: 'providerName',
      key: 'providerName',
      width: 120,
      render: (text: string) => <Tag color="blue">{text}</Tag>,
    },
    {
      title: 'API 地址',
      dataIndex: 'baseUrl',
      key: 'baseUrl',
      width: 200,
      ellipsis: true,
      render: (text: string) => text || '默认',
    },
    {
      title: '默认模型',
      dataIndex: 'defaultModel',
      key: 'defaultModel',
      width: 150,
      ellipsis: true,
      render: (text: string) => text || '-',
    },
    {
      title: '状态',
      dataIndex: 'enabled',
      key: 'enabled',
      width: 80,
      render: (enabled: boolean) => (
        <Tag color={enabled ? 'success' : 'default'}>
          {enabled ? '启用' : '禁用'}
        </Tag>
      ),
    },
    {
      title: '默认',
      dataIndex: 'isDefault',
      key: 'isDefault',
      width: 80,
      render: (isDefault: boolean) => (
        isDefault ? <Tag color="gold">默认</Tag> : null
      ),
    },
    {
      title: '操作',
      key: 'action',
      width: 180,
      render: (_, record) => (
        <Space size="small">
          <Button
            type="link"
            size="small"
            icon={<EditOutlined />}
            onClick={() => handleEditConfig(record)}
          >
            编辑
          </Button>
          {!record.isDefault && (
            <Button
              type="link"
              size="small"
              icon={<CheckOutlined />}
              onClick={() => handleSetDefault(record.id)}
            >
              设为默认
            </Button>
          )}
          <Popconfirm
            title="确定要删除此配置吗？"
            onConfirm={() => handleDeleteConfig(record.id)}
            okText="确定"
            cancelText="取消"
          >
            <Button
              type="link"
              size="small"
              danger
              icon={<DeleteOutlined />}
            >
              删除
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ]

  // 根据选择的提供商获取支持的模型列表
  const getSupportedModels = () => {
    const provider = configForm.getFieldValue('provider')
    const providerInfo = providers.find(p => p.id === provider)
    return providerInfo?.supportedModels || []
  }

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <Title level={2}>设置</Title>
        <Paragraph type="secondary">管理您的账户和系统设置</Paragraph>
      </div>

      <Tabs activeKey={activeTab} onChange={setActiveTab}>
        <Tabs.TabPane tab="个人资料" key="profile">
          <Card>
            <Form
              form={profileForm}
              layout="vertical"
              initialValues={{
                username: user?.username,
                email: user?.email,
              }}
              onFinish={handleProfileSubmit}
            >
              <Form.Item label="头像">
                <Upload
                  accept="image/*"
                  showUploadList={false}
                  beforeUpload={handleAvatarUpload}
                >
                  <div className={styles.avatarUpload}>
                    <Avatar size={80} icon={<UserOutlined />} src={user?.avatarUrl} />
                    <div className={styles.avatarUploadText}>
                      <UploadOutlined /> 点击上传
                    </div>
                  </div>
                </Upload>
              </Form.Item>

              <Form.Item
                label="用户名"
                name="username"
                rules={[
                  { required: true, message: '请输入用户名' },
                  { min: 3, max: 20, message: '用户名长度应在3-20个字符之间' }
                ]}
              >
                <Input placeholder="请输入用户名" />
              </Form.Item>

              <Form.Item
                label="邮箱"
                name="email"
                rules={[
                  { required: true, message: '请输入邮箱' },
                  { type: 'email', message: '请输入有效的邮箱地址' }
                ]}
              >
                <Input placeholder="请输入邮箱" />
              </Form.Item>

              <Form.Item>
                <Button type="primary" htmlType="submit" loading={loading} icon={<SaveOutlined />}>
                  保存更改
                </Button>
              </Form.Item>
            </Form>
          </Card>
        </Tabs.TabPane>

        <Tabs.TabPane tab="修改密码" key="password">
          <Card>
            <Form
              form={passwordForm}
              layout="vertical"
              onFinish={handlePasswordSubmit}
            >
              <Form.Item
                label="当前密码"
                name="currentPassword"
                rules={[{ required: true, message: '请输入当前密码' }]}
              >
                <Input.Password prefix={<LockOutlined />} placeholder="请输入当前密码" />
              </Form.Item>

              <Form.Item
                label="新密码"
                name="newPassword"
                rules={[
                  { required: true, message: '请输入新密码' },
                  { min: 8, message: '密码长度至少为8个字符' },
                  { pattern: /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)[a-zA-Z\d@$!%*?&]{8,}$/, message: '密码必须包含大小写字母和数字' }
                ]}
              >
                <Input.Password prefix={<LockOutlined />} placeholder="请输入新密码" />
              </Form.Item>

              <Form.Item
                label="确认新密码"
                name="confirmPassword"
                dependencies={['newPassword']}
                rules={[
                  { required: true, message: '请确认新密码' },
                  ({ getFieldValue }) => ({
                    validator(_, value) {
                      if (!value || getFieldValue('newPassword') === value) {
                        return Promise.resolve()
                      }
                      return Promise.reject(new Error('两次输入的密码不一致'))
                    },
                  }),
                ]}
              >
                <Input.Password prefix={<LockOutlined />} placeholder="请确认新密码" />
              </Form.Item>

              <Form.Item>
                <Button type="primary" htmlType="submit" loading={loading}>
                  修改密码
                </Button>
              </Form.Item>
            </Form>
          </Card>
        </Tabs.TabPane>

        <Tabs.TabPane 
          tab={<span><ApiOutlined /> 模型配置</span>} 
          key="llm"
        >
          <Card>
            <div style={{ marginBottom: 16, display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <div>
                <Text strong>LLM 提供商配置</Text>
                <br />
                <Text type="secondary">
                  配置您的大语言模型提供商，支持 OpenAI、阿里云 DashScope、Ollama 等
                </Text>
              </div>
              <Button
                type="primary"
                icon={<PlusOutlined />}
                onClick={handleAddConfig}
              >
                添加配置
              </Button>
            </div>

            <Spin spinning={llmLoading}>
              <Table
                columns={llmConfigColumns}
                dataSource={llmConfigs}
                rowKey="id"
                pagination={false}
                locale={{ emptyText: '暂无配置，请点击"添加配置"创建' }}
              />
            </Spin>
          </Card>
        </Tabs.TabPane>

        <Tabs.TabPane tab="系统设置" key="system">
          <Card>
            <Form layout="vertical">
              <Form.Item label="默认语言">
                <Input defaultValue="简体中文" disabled />
              </Form.Item>
              <Form.Item label="时区">
                <Input defaultValue="UTC+8 北京时间" disabled />
              </Form.Item>
              <Form.Item label="日期格式">
                <Input defaultValue="YYYY-MM-DD" disabled />
              </Form.Item>
              <Form.Item>
                <Button type="primary">保存设置</Button>
              </Form.Item>
            </Form>
          </Card>
        </Tabs.TabPane>
      </Tabs>

      {/* LLM 配置弹窗 */}
      <Modal
        title={editingConfig ? '编辑 LLM 配置' : '添加 LLM 配置'}
        open={configModalVisible}
        onCancel={() => setConfigModalVisible(false)}
        footer={null}
        width={600}
      >
        <Form
          form={configForm}
          layout="vertical"
          onFinish={handleConfigSubmit}
        >
          <Form.Item
            label="配置名称"
            name="name"
            rules={[{ required: true, message: '请输入配置名称' }]}
          >
            <Input placeholder="例如：我的 OpenAI 配置" />
          </Form.Item>

          <Form.Item
            label="LLM 提供商"
            name="provider"
            rules={[{ required: true, message: '请选择提供商' }]}
          >
            <Select placeholder="请选择提供商" disabled={!!editingConfig}>
              {providers.map(p => (
                <Select.Option key={p.id} value={p.id}>
                  {p.name} - {p.description}
                </Select.Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item
            noStyle
            shouldUpdate={(prev, cur) => prev.provider !== cur.provider}
          >
            {({ getFieldValue }) => {
              const provider = getFieldValue('provider')
              const providerInfo = providers.find(p => p.id === provider)
              return (
                <>
                  {providerInfo?.requiresApiKey && (
                    <Form.Item
                      label="API Key"
                      name="apiKey"
                      rules={[
                        { required: !editingConfig, message: '请输入 API Key' }
                      ]}
                    >
                      <Input.Password 
                        placeholder={editingConfig ? '留空则保持原有密钥' : '请输入 API Key'} 
                      />
                    </Form.Item>
                  )}

                  {providerInfo?.requiresBaseUrl && (
                    <Form.Item
                      label="API 地址"
                      name="baseUrl"
                    >
                      <Input placeholder={providerInfo.defaultBaseUrl || '请输入 API 地址'} />
                    </Form.Item>
                  )}

                  <Form.Item
                    label="默认模型"
                    name="defaultModel"
                  >
                    <Select placeholder="请选择默认模型" allowClear>
                      {(providerInfo?.supportedModels || []).map(model => (
                        <Select.Option key={model} value={model}>
                          {model}
                        </Select.Option>
                      ))}
                    </Select>
                  </Form.Item>
                </>
              )
            }}
          </Form.Item>

          <Form.Item
            label="启用状态"
            name="enabled"
            valuePropName="checked"
          >
            <Switch checkedChildren="启用" unCheckedChildren="禁用" />
          </Form.Item>

          <Form.Item
            label="设为默认"
            name="isDefault"
            valuePropName="checked"
          >
            <Switch checkedChildren="是" unCheckedChildren="否" />
          </Form.Item>

          <Form.Item>
            <Space>
              <Button type="primary" htmlType="submit">
                {editingConfig ? '保存' : '创建'}
              </Button>
              <Button onClick={() => setConfigModalVisible(false)}>
                取消
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}

export default Settings
