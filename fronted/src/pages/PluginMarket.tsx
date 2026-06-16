import React, { useState, useEffect } from 'react'
import {
  Card,
  Typography,
  Row,
  Col,
  Button,
  Tag,
  Space,
  Input,
  Tabs,
  Modal,
  Descriptions,
  Spin,
  message,
  Empty,
  Badge,
  Tooltip,
  Popconfirm,
  Divider,
  Switch,
  Form,
  Select,
  InputNumber
} from 'antd'
import {
  DownloadOutlined,
  SearchOutlined,
  CheckCircleOutlined,
  InfoCircleOutlined,
  SettingOutlined,
  UserOutlined,
  ClockCircleOutlined,
  ToolOutlined,
  DeleteOutlined,
  PlusOutlined,
  AppstoreOutlined,
  DatabaseOutlined,
  EyeOutlined,
  CodeOutlined,
  PlayCircleOutlined,
  ApiOutlined,
  KeyOutlined,
  SafetyCertificateOutlined,
  StarOutlined
} from '@ant-design/icons'
import { pluginApi } from '@/services/pluginApi'
import { authApi } from '@/services/authApi'
import { useAuthStore } from '@/store/authStore'
import type { Plugin } from '@/types'
import styles from './PluginMarket.module.css'

const { Title, Paragraph, Text } = Typography
const { Search } = Input
const { TextArea } = Input

interface Category {
  key: string
  label: string
  icon: React.ReactNode
}

const categories: Category[] = [
  { key: 'all', label: '全部', icon: <AppstoreOutlined /> },
  { key: 'search', label: '搜索', icon: <SearchOutlined /> },
  { key: 'database', label: '数据库', icon: <DatabaseOutlined /> },
  { key: 'vision', label: '视觉', icon: <EyeOutlined /> },
  { key: 'tool', label: '工具', icon: <ToolOutlined /> },
  { key: 'code', label: '代码', icon: <CodeOutlined /> },
]

interface Workspace {
  id: string
  name: string
  description?: string
}

interface PluginInstallation {
  id: string
  workspaceId: string
  pluginId: string
  pluginName: string
  isActive: boolean
  installedAt: string
  updatedAt: string
  apiKeyMask?: string
  pluginIcon?: string
  pluginDescription?: string
}

const PluginMarket: React.FC = () => {
  const [activeTab, setActiveTab] = useState('all')
  const [searchText, setSearchText] = useState('')
  const [plugins, setPlugins] = useState<Plugin[]>([])
  const [loading, setLoading] = useState(false)
  const [detailModalVisible, setDetailModalVisible] = useState(false)
  const [selectedPlugin, setSelectedPlugin] = useState<Plugin | null>(null)
  const [installing, setInstalling] = useState<string | null>(null)
  const [viewMode, setViewMode] = useState<'market' | 'installed'>('market')
  const [isImportModalOpen, setIsImportModalOpen] = useState(false)
  const [importForm] = Form.useForm()
  const [importing, setImporting] = useState(false)
  const [workspaces, setWorkspaces] = useState<Workspace[]>([])
  const [currentWorkspace, setCurrentWorkspace] = useState<Workspace | null>(null)
  const [workspaceLoading, setWorkspaceLoading] = useState(false)

  // 已安装插件列表
  const [installedPlugins, setInstalledPlugins] = useState<PluginInstallation[]>([])
  
  // API KEY 配置弹窗
  const [configModalVisible, setConfigModalVisible] = useState(false)
  const [configuringPlugin, setConfiguringPlugin] = useState<PluginInstallation | null>(null)
  const [apiKey, setApiKey] = useState('')
  const [configLoading, setConfigLoading] = useState(false)

  // 获取工作空间列表
  const fetchWorkspaces = async () => {
    setWorkspaceLoading(true)
    try {
      const data = await authApi.getWorkspaces()
      if (data && data.length > 0) {
        setWorkspaces(data)
        setCurrentWorkspace(data[0])
        useAuthStore.getState().setWorkspaceId(data[0].id)
      }
    } catch (error) {
      console.error('Failed to fetch workspaces:', error)
    } finally {
      setWorkspaceLoading(false)
    }
  }

  // 切换工作空间
  const handleSwitchWorkspace = (workspaceId: string) => {
    const workspace = workspaces.find(w => w.id === workspaceId)
    if (workspace) {
      setCurrentWorkspace(workspace)
      useAuthStore.getState().setWorkspaceId(workspaceId)
      message.success(`已切换到工作空间：${workspace.name}`)
      fetchPlugins()
      fetchInstalledPlugins()
    }
  }

  // 获取插件市场列表
  const fetchPlugins = async () => {
    setLoading(true)
    try {
      const response: any = await pluginApi.getMarketPlugins()
      if (response) {
        let pluginsData = Array.isArray(response) ? response : (response.content || response.data || [])
        // 去重：按插件名称去重
        const seenNames = new Set<string>()
        pluginsData = pluginsData.filter((plugin: Plugin) => {
          if (seenNames.has(plugin.name)) {
            return false
          }
          seenNames.add(plugin.name)
          return true
        })
        setPlugins(pluginsData)
      }
    } catch (error) {
      console.error('Failed to fetch plugins:', error)
      setPlugins([])
    } finally {
      setLoading(false)
    }
  }

  // 获取已安装插件列表
  const fetchInstalledPlugins = async () => {
    const workspaceId = currentWorkspace?.id || useAuthStore.getState().workspaceId
    if (!workspaceId) return

    try {
      const response: any = await pluginApi.getInstalledPlugins(workspaceId)
      if (response) {
        const installedData = Array.isArray(response) ? response : (response.content || response.data || [])
        setInstalledPlugins(installedData)
      }
    } catch (error) {
      console.error('Failed to fetch installed plugins:', error)
      setInstalledPlugins([])
    }
  }

  useEffect(() => {
    fetchWorkspaces()
    fetchPlugins()
    fetchInstalledPlugins()
  }, [viewMode])

  // 检查插件是否已安装（通过名称匹配，因为后端安装时会创建新的UUID）
  const isPluginInstalled = (plugin: Plugin) => {
    return installedPlugins.some(p => 
      p.pluginName === plugin.name || 
      p.pluginId === plugin.id
    )
  }

  // 获取插件的安装记录
  const getPluginInstallation = (plugin: Plugin) => {
    return installedPlugins.find(p => 
      p.pluginName === plugin.name || 
      p.pluginId === plugin.id
    )
  }

  // 检查插件是否已配置API KEY
  const isPluginConfigured = (plugin: Plugin) => {
    const installed = getPluginInstallation(plugin)
    return installed?.apiKeyMask != null && installed.apiKeyMask !== ''
  }

  // 过滤插件
  const filteredPlugins = plugins.filter(plugin => {
    const matchesSearch = searchText === '' ||
      plugin.name?.toLowerCase().includes(searchText.toLowerCase()) ||
      plugin.description?.toLowerCase().includes(searchText.toLowerCase()) ||
      (plugin.tags && plugin.tags.some(tag => tag.toLowerCase().includes(searchText.toLowerCase())))

    const matchesCategory = viewMode === 'installed' || activeTab === 'all' || plugin.category === activeTab

    return matchesSearch && matchesCategory
  })

  // 安装插件
  const handleInstall = async (pluginId: string) => {
    const workspaceId = currentWorkspace?.id || useAuthStore.getState().workspaceId
    if (!workspaceId) {
      message.error('请先选择工作空间')
      return
    }
    setInstalling(pluginId)
    try {
      await pluginApi.installPlugin(pluginId, workspaceId)
      message.success('插件安装成功，请配置API KEY')
      
      // 从插件市场列表中移除已安装的插件
      setPlugins(prev => prev.filter(p => p.id !== pluginId))
      
      // 刷新已安装列表并切换到已安装视图
      const response: any = await pluginApi.getInstalledPlugins(workspaceId)
      const installedData = Array.isArray(response) ? response : (response.content || response.data || [])
      setInstalledPlugins(installedData)
      
      // 切换到已安装视图
      setViewMode('installed')
      
      // 安装成功后打开配置弹窗
      const newInstalled = installedData.find((p: PluginInstallation) => p.pluginId === pluginId)
      if (newInstalled) {
        openConfigModal(newInstalled)
      }
    } catch (error) {
      message.error('插件安装失败')
    } finally {
      setInstalling(null)
    }
  }

  // 打开配置弹窗
  const openConfigModal = (installation: PluginInstallation) => {
    setConfiguringPlugin(installation)
    setApiKey('')
    setConfigModalVisible(true)
  }

  // 保存API KEY配置
  const handleSaveApiKey = async () => {
    if (!configuringPlugin) return
    
    const workspaceId = currentWorkspace?.id || useAuthStore.getState().workspaceId
    if (!workspaceId) {
      message.error('请先选择工作空间')
      return
    }

    if (!apiKey.trim()) {
      message.error('请输入API KEY')
      return
    }

    setConfigLoading(true)
    try {
      await pluginApi.configurePlugin(configuringPlugin.pluginId, workspaceId, { apiKey })
      message.success('API KEY配置成功')
      setConfigModalVisible(false)
      fetchInstalledPlugins()
    } catch (error) {
      message.error('配置失败')
    } finally {
      setConfigLoading(false)
    }
  }

  // 卸载插件
  const handleUninstall = async (pluginId: string) => {
    const workspaceId = currentWorkspace?.id || useAuthStore.getState().workspaceId
    if (!workspaceId) {
      message.error('请先选择工作空间')
      return
    }
    try {
      await pluginApi.uninstallPlugin(pluginId, workspaceId)
      message.success('插件卸载成功')
      fetchInstalledPlugins()
      fetchPlugins()
    } catch (error) {
      message.error('插件卸载失败')
    }
  }

  // 查看插件详情
  const handleViewDetail = (plugin: Plugin) => {
    setSelectedPlugin(plugin)
    setDetailModalVisible(true)
  }

  // 导入插件
  const handleImport = async (values: any) => {
    const workspaceId = currentWorkspace?.id || useAuthStore.getState().workspaceId
    if (!workspaceId) {
      message.error('请先选择工作空间')
      return
    }

    setImporting(true)
    try {
      await pluginApi.importPlugin({
        name: values.name,
        nameEn: values.nameEn,
        description: values.description,
        category: values.category,
        openapiUrl: values.openapiUrl,
        openapiContent: values.openapiContent,
        workspaceId: workspaceId
      })
      message.success('插件导入成功')
      setIsImportModalOpen(false)
      importForm.resetFields()
      setViewMode('installed')
      fetchInstalledPlugins()
    } catch (error: any) {
      const errorMsg = error?.response?.data?.message || error?.message || '未知错误'
      message.error('插件导入失败: ' + errorMsg)
    } finally {
      setImporting(false)
    }
  }

  // 获取分类图标
  const getCategoryIcon = (categoryKey: string) => {
    const category = categories.find(c => c.key === categoryKey)
    return category?.icon || <AppstoreOutlined />
  }

  // 获取分类颜色
  const getCategoryColor = (categoryKey: string) => {
    const colors: Record<string, string> = {
      search: 'linear-gradient(135deg, #4285f4 0%, #34a853 100%)',
      database: 'linear-gradient(135deg, #ff6b6b 0%, #feca57 100%)',
      vision: 'linear-gradient(135deg, #a29bfe 0%, #6c5ce7 100%)',
      tool: 'linear-gradient(135deg, #00b894 0%, #00cec9 100%)',
      code: 'linear-gradient(135deg, #fdcb6e 0%, #e17055 100%)',
    }
    return colors[categoryKey] || 'linear-gradient(135deg, #667eea 0%, #764ba2 100%)'
  }

  // 渲染插件卡片 - Dify风格
  const renderPluginCard = (plugin: Plugin) => {
    const installed = isPluginInstalled(plugin)
    const configured = isPluginConfigured(plugin)

    return (
      <Col xs={24} sm={12} lg={8} xl={6} key={plugin.id}>
        <Card
          hoverable
          className={styles.pluginCard}
          bordered={false}
        >
          <div className={styles.cardTop}>
            <div className={styles.pluginIconWrap}>
              <div 
                className={styles.pluginIcon} 
                style={{ background: getCategoryColor(plugin.category) }}
              >
                {getCategoryIcon(plugin.category)}
              </div>
              {plugin.isOfficial && (
                <Tooltip title="官方认证">
                  <SafetyCertificateOutlined className={styles.verifiedBadge} />
                </Tooltip>
              )}
            </div>
            
            <div className={styles.pluginTitleWrap}>
              <Title level={5} className={styles.pluginName} ellipsis={{ rows: 1 }}>
                {plugin.name}
              </Title>
              <Text type="secondary" className={styles.pluginAuthor}>
                {plugin.author || '官方'}
              </Text>
            </div>
          </div>

          <Paragraph className={styles.pluginDesc} ellipsis={{ rows: 2 }}>
            {plugin.description}
          </Paragraph>

          <div className={styles.pluginTags}>
            {plugin.tags?.slice(0, 3).map(tag => (
              <Tag key={tag} className={styles.tagItem}>#{tag}</Tag>
            ))}
          </div>

          <div className={styles.cardFooter}>
            <div className={styles.installCount}>
              <DownloadOutlined /> {(plugin.installCount || 0).toLocaleString()}
            </div>
            <Space size={8}>
              <Button
                type="text"
                className={styles.detailBtn}
                onClick={() => handleViewDetail(plugin)}
              >
                详情 →
              </Button>
              {installed ? (
                <Button
                  type="primary"
                  className={styles.installedBtn}
                  icon={<CheckCircleOutlined />}
                >
                  已安装
                </Button>
              ) : (
                <Button
                  type="primary"
                  className={styles.installBtn}
                  loading={installing === plugin.id}
                  onClick={() => handleInstall(plugin.id)}
                >
                  安装
                </Button>
              )}
            </Space>
          </div>
        </Card>
      </Col>
    )
  }

  // 渲染已安装插件卡片
  const renderInstalledCard = (installation: PluginInstallation) => {
    const configured = installation.apiKeyMask != null && installation.apiKeyMask !== ''
    
    return (
      <Col xs={24} sm={12} lg={8} xl={6} key={installation.id}>
        <Card
          hoverable
          className={styles.pluginCard}
          bordered={false}
        >
          <div className={styles.cardTop}>
            <div className={styles.pluginIconWrap}>
              <div className={styles.pluginIcon} style={{ background: 'linear-gradient(135deg, #667eea 0%, #764ba2 100%)' }}>
                <ToolOutlined />
              </div>
            </div>
            
            <div className={styles.pluginTitleWrap}>
              <Title level={5} className={styles.pluginName} ellipsis={{ rows: 1 }}>
                {installation.pluginName}
              </Title>
              <Space size={4}>
                <Badge status="success" />
                <Text type="secondary">已安装</Text>
              </Space>
            </div>
          </div>

          <Paragraph className={styles.pluginDesc} ellipsis={{ rows: 2 }}>
            {installation.pluginDescription || '插件已安装，点击配置API KEY'}
          </Paragraph>

          <div className={styles.configStatus}>
            {configured ? (
              <Tag icon={<CheckCircleOutlined />} color="success">
                API KEY 已配置
              </Tag>
            ) : (
              <Tag icon={<SettingOutlined />} color="warning">
                待配置 API KEY
              </Tag>
            )}
          </div>

          <div className={styles.cardFooter}>
            <Text type="secondary" className={styles.installTime}>
              <ClockCircleOutlined /> {new Date(installation.installedAt).toLocaleDateString()}
            </Text>
            <Space size={8}>
              <Button
                type="primary"
                icon={<KeyOutlined />}
                className={styles.configBtn}
                onClick={() => openConfigModal(installation)}
              >
                {configured ? '修改配置' : '配置'}
              </Button>
              <Popconfirm
                title="确认移除"
                description="移除后该插件将无法使用，是否继续？"
                onConfirm={(e) => {
                  e?.stopPropagation()
                  handleUninstall(installation.pluginId)
                }}
                okText="确认"
                cancelText="取消"
                okButtonProps={{ danger: true }}
              >
                <Button
                  danger
                  icon={<DeleteOutlined />}
                  onClick={(e) => e.stopPropagation()}
                />
              </Popconfirm>
            </Space>
          </div>
        </Card>
      </Col>
    )
  }

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <div className={styles.headerTitle}>
          <Title level={3}>插件广场</Title>
          <Paragraph type="secondary">
            发现和安装插件，扩展您的AI应用功能
          </Paragraph>
        </div>
        <Space size={12}>
          <Select
            placeholder="选择工作空间"
            value={currentWorkspace?.id}
            onChange={handleSwitchWorkspace}
            loading={workspaceLoading}
            style={{ width: 180 }}
            options={workspaces.map(w => ({ label: w.name, value: w.id }))}
          />
          <Button
            type={viewMode === 'market' ? 'primary' : 'default'}
            icon={<AppstoreOutlined />}
            onClick={() => setViewMode('market')}
          >
            插件市场
          </Button>
          <Badge count={installedPlugins.length} size="small">
            <Button
              type={viewMode === 'installed' ? 'primary' : 'default'}
              icon={<CheckCircleOutlined />}
              onClick={() => setViewMode('installed')}
            >
              已安装
            </Button>
          </Badge>
        </Space>
      </div>

      <div className={styles.toolbar}>
        <Search
          placeholder="搜索插件名称、描述或标签"
          allowClear
          enterButton={<><SearchOutlined /> 搜索</>}
          size="large"
          value={searchText}
          onChange={(e) => setSearchText(e.target.value)}
          style={{ width: 400 }}
        />
        <Button
          type="primary"
          icon={<PlusOutlined />}
          size="large"
          onClick={() => setIsImportModalOpen(true)}
        >
          导入插件
        </Button>
      </div>

      {viewMode === 'market' ? (
        <Tabs
          activeKey={activeTab}
          onChange={setActiveTab}
          type="card"
          className={styles.categoryTabs}
        >
          {categories.map(category => (
            <Tabs.TabPane
              tab={
                <span>
                  {category.icon}
                  {category.label}
                </span>
              }
              key={category.key}
            >
              <Spin spinning={loading}>
                {filteredPlugins.length > 0 ? (
                  <Row gutter={[16, 16]}>
                    {filteredPlugins.map(renderPluginCard)}
                  </Row>
                ) : (
                  <Empty
                    description="暂无插件"
                    image={Empty.PRESENTED_IMAGE_SIMPLE}
                  />
                )}
              </Spin>
            </Tabs.TabPane>
          ))}
        </Tabs>
      ) : (
        <div className={styles.installedSection}>
          <Spin spinning={loading}>
            {installedPlugins.length > 0 ? (
              <Row gutter={[16, 16]}>
                {installedPlugins.map(renderInstalledCard)}
              </Row>
            ) : (
              <Empty
                description="暂无已安装的插件"
                image={Empty.PRESENTED_IMAGE_SIMPLE}
              >
                <Button type="primary" onClick={() => setViewMode('market')}>
                  <PlusOutlined /> 去插件市场
                </Button>
              </Empty>
            )}
          </Spin>
        </div>
      )}

      {/* 插件详情弹窗 */}
      <Modal
        title="插件详情"
        open={detailModalVisible}
        onCancel={() => setDetailModalVisible(false)}
        footer={null}
        width={700}
      >
        {selectedPlugin && (
          <div className={styles.detailContent}>
            <div className={styles.detailHeader}>
              <div 
                className={styles.detailIcon}
                style={{ background: getCategoryColor(selectedPlugin.category) }}
              >
                {getCategoryIcon(selectedPlugin.category)}
              </div>
              <div className={styles.detailTitle}>
                <Title level={4}>{selectedPlugin.name}</Title>
                <Space>
                  <Tag color="blue">v{selectedPlugin.version}</Tag>
                  <Tag icon={<UserOutlined />} color="default">{selectedPlugin.author}</Tag>
                  {selectedPlugin.isOfficial && (
                    <Tag icon={<SafetyCertificateOutlined />} color="success">官方认证</Tag>
                  )}
                  {isPluginInstalled(selectedPlugin) && (
                    <Tag icon={<CheckCircleOutlined />} color="success">已安装</Tag>
                  )}
                </Space>
              </div>
            </div>

            <Divider />

            <Descriptions column={2} className={styles.detailDesc}>
              <Descriptions.Item label="分类">
                {categories.find(c => c.key === selectedPlugin.category)?.label || selectedPlugin.category}
              </Descriptions.Item>
              <Descriptions.Item label="下载次数">
                {(selectedPlugin.installCount || 0).toLocaleString()}
              </Descriptions.Item>
              <Descriptions.Item label="标签" span={2}>
                {selectedPlugin.tags?.map(tag => (
                  <Tag key={tag}>#{tag}</Tag>
                )) || '无标签'}
              </Descriptions.Item>
            </Descriptions>

            <div className={styles.detailSection}>
              <Title level={5}>插件介绍</Title>
              <Paragraph>{selectedPlugin.description}</Paragraph>
            </div>

            <Divider />

            <div className={styles.detailActions}>
              {isPluginInstalled(selectedPlugin) ? (
                <Space>
                  <Button
                    type="primary"
                    icon={<KeyOutlined />}
                    onClick={() => {
                      const installation = getPluginInstallation(selectedPlugin)
                      if (installation) {
                        setDetailModalVisible(false)
                        openConfigModal(installation)
                      }
                    }}
                  >
                    配置 API KEY
                  </Button>
                  <Popconfirm
                    title="确认卸载"
                    description="卸载后该插件将无法使用，是否继续？"
                    onConfirm={() => {
                      const installation = getPluginInstallation(selectedPlugin)
                      if (installation) {
                        handleUninstall(installation.pluginId)
                      }
                      setDetailModalVisible(false)
                    }}
                  >
                    <Button danger icon={<DeleteOutlined />}>
                      卸载插件
                    </Button>
                  </Popconfirm>
                </Space>
              ) : (
                <Button
                  type="primary"
                  size="large"
                  icon={<DownloadOutlined />}
                  loading={installing === selectedPlugin.id}
                  onClick={() => {
                    handleInstall(selectedPlugin.id)
                    setDetailModalVisible(false)
                  }}
                >
                  安装插件
                </Button>
              )}
            </div>
          </div>
        )}
      </Modal>

      {/* API KEY 配置弹窗 */}
      <Modal
        title={
          <Space>
            <KeyOutlined />
            <span>配置 API KEY</span>
          </Space>
        }
        open={configModalVisible}
        onCancel={() => setConfigModalVisible(false)}
        onOk={handleSaveApiKey}
        confirmLoading={configLoading}
        okText="保存配置"
        cancelText="取消"
        width={500}
      >
        {configuringPlugin && (
          <div className={styles.configModalContent}>
            <div className={styles.configPluginInfo}>
              <div className={styles.configPluginIcon}>
                <ToolOutlined />
              </div>
              <div>
                <Title level={5}>{configuringPlugin.pluginName}</Title>
                <Text type="secondary">{configuringPlugin.pluginDescription}</Text>
              </div>
            </div>
            
            <Divider />
            
            <div className={styles.apiKeySection}>
              <div className={styles.apiKeyLabel}>
                <ApiOutlined /> API Key
              </div>
              <Input.Password
                placeholder="请输入您的 API Key"
                value={apiKey}
                onChange={(e) => setApiKey(e.target.value)}
                size="large"
                className={styles.apiKeyInput}
              />
              <Text type="secondary" className={styles.apiKeyHint}>
                您的 API Key 将被加密存储，确保数据安全。请勿与他人共享您的 Key。
              </Text>
            </div>

            {configuringPlugin.apiKeyMask && (
              <div className={styles.currentKeyInfo}>
                <Text type="secondary">
                  当前已配置: {configuringPlugin.apiKeyMask}
                </Text>
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* 导入插件弹窗 */}
      <Modal
        title="导入插件"
        open={isImportModalOpen}
        onCancel={() => setIsImportModalOpen(false)}
        footer={null}
        width={600}
      >
        <Form
          form={importForm}
          layout="vertical"
          onFinish={handleImport}
        >
          <Form.Item
            name="name"
            label="插件名称"
            rules={[{ required: true, message: '请输入插件名称' }]}
          >
            <Input placeholder="请输入插件名称" />
          </Form.Item>

          <Form.Item
            name="nameEn"
            label="英文名称"
          >
            <Input placeholder="请输入英文名称（可选）" />
          </Form.Item>

          <Form.Item
            name="category"
            label="分类"
            rules={[{ required: true, message: '请选择分类' }]}
            initialValue="tool"
          >
            <Select placeholder="请选择分类">
              <Select.Option value="search">搜索</Select.Option>
              <Select.Option value="database">数据库</Select.Option>
              <Select.Option value="vision">视觉</Select.Option>
              <Select.Option value="tool">工具</Select.Option>
              <Select.Option value="code">代码</Select.Option>
            </Select>
          </Form.Item>

          <Form.Item
            name="description"
            label="描述"
          >
            <TextArea rows={3} placeholder="请输入插件描述（可选）" />
          </Form.Item>

          <Form.Item
            name="openapiUrl"
            label="OpenAPI URL"
          >
            <Input placeholder="https://example.com/openapi.json（可选）" />
          </Form.Item>

          <Form.Item
            name="openapiContent"
            label="OpenAPI 内容"
            rules={[{ required: true, message: '请输入 OpenAPI JSON 内容' }]}
          >
            <TextArea
              rows={10}
              placeholder={`{
  "openapi": "3.0.0",
  "info": { "title": "My API", "version": "1.0.0" },
  "paths": { ... }
}`}
            />
          </Form.Item>

          <Form.Item>
            <Space>
              <Button onClick={() => setIsImportModalOpen(false)}>
                取消
              </Button>
              <Button type="primary" htmlType="submit" loading={importing}>
                导入
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}

export default PluginMarket