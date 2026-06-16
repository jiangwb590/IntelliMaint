import React, { useState, useEffect } from 'react'
import {
  Card,
  Typography,
  Row,
  Col,
  Button,
  Tag,
  Tabs,
  Input,
  message,
  Spin,
  Pagination,
  Dropdown,
  Modal,
} from 'antd'
import {
  DownloadOutlined,
  SearchOutlined,
  MoreOutlined,
  PlusOutlined,
  RobotOutlined,
  MessageOutlined,
  NodeIndexOutlined,
} from '@ant-design/icons'
import type { App } from '@/types'
import { appApi } from '@/services/appApi'
import styles from './AppMarket.module.css'

const { Title, Text, Paragraph } = Typography
const { TabPane } = Tabs
const { Search } = Input

const AppMarket: React.FC = () => {
  const [apps, setApps] = useState<App[]>([])
  const [loading, setLoading] = useState(false)
  const [activeTab, setActiveTab] = useState('all')
  const [searchQuery, setSearchQuery] = useState('')
  const [pagination, setPagination] = useState({
    current: 1,
    pageSize: 12,
    total: 0,
  })
  const [selectedApp, setSelectedApp] = useState<App | null>(null)
  const [isInstallModalOpen, setIsInstallModalOpen] = useState(false)

  const categories = [
    { key: 'all', label: '全部' },
    { key: 'assistant', label: '助手' },
    { key: 'hr', label: '人力资源' },
    { key: 'writing', label: '写作' },
    { key: 'marketing', label: '营销' },
    { key: 'ecommerce', label: '电商' },
    { key: 'other', label: '其他' },
  ]

  useEffect(() => {
    fetchApps()
  }, [activeTab])

  const fetchApps = async () => {
    setLoading(true)
    try {
      const params: any = {
        page: pagination.current - 1,
        size: pagination.pageSize,
      }
      // 按业务分类查询
      if (activeTab !== 'all') {
        params.category = activeTab
      }
      console.log('Fetching market apps with params:', params)
      const response: any = await appApi.getMarketApps(params)
      console.log('Market apps response:', response)
      
      // 防御性处理，防止后端返回的数据结构不符合预期
      let appsList: App[] = []
      if (Array.isArray(response)) {
        appsList = response
      } else if (response?.content && Array.isArray(response.content)) {
        appsList = response.content
      } else if (response?.data && Array.isArray(response.data)) {
        appsList = response.data
      }
      
      console.log('Parsed apps list:', appsList)
      setApps(appsList)
      setPagination(prev => ({
        ...prev,
        total: response?.totalElements || appsList.length || 0,
      }))
    } catch (error) {
      console.error('Failed to fetch market apps:', error)
      message.error('获取应用列表失败')
      setApps([])
      setPagination(prev => ({
        ...prev,
        total: 0,
      }))
    } finally {
      setLoading(false)
    }
  }

  const handleInstall = (app: App) => {
    setSelectedApp(app)
    setIsInstallModalOpen(true)
  }

  const confirmInstall = async () => {
    if (!selectedApp) return
    try {
      message.success(`"${selectedApp.name}" 安装成功！`)
      setIsInstallModalOpen(false)
      setSelectedApp(null)
    } catch (error) {
      message.error('安装失败')
    }
  }

  const handleAddToWorkspace = (app: App, e: React.MouseEvent) => {
    e.stopPropagation()
    message.success(`"${app.name}" 已添加到工作区`)
  }

  const getAppIcon = (app: App) => {
    if (!app) return '📱'
    if (app.icon) return app.icon
    switch (app.mode) {
      case 'chat':
        return '💬'
      case 'workflow':
        return '🔀'
      case 'agent':
        return '🤖'
      default:
        return '📱'
    }
  }

  const getMoreMenu = (app: App) => ({
    items: [
      {
        key: 'add',
        label: '添加到工作区',
        onClick: (e: any) => handleAddToWorkspace(app, e.domEvent),
      },
      {
        key: 'detail',
        label: '查看详情',
      },
    ],
  })

  const renderAppCard = (app: App) => (
    <Col xs={24} sm={12} md={8} lg={8} key={app.id}>
      <Card className={styles.appCard} hoverable>
        <div className={styles.cardHeader}>
          <div className={styles.appIcon}>{getAppIcon(app)}</div>
          <Dropdown menu={getMoreMenu(app)} placement="bottomRight">
            <Button
              type="text"
              icon={<MoreOutlined />}
              className={styles.moreBtn}
              onClick={(e) => e.stopPropagation()}
            />
          </Dropdown>
        </div>
        <div className={styles.cardContent}>
          <div className={styles.appTitle}>
            <Text className={styles.appName}>{app.name}</Text>
          {app.modelConfig ? (
            <Tag className={styles.providerTag}>
              {app.modelConfig.provider} · {app.modelConfig.model}
            </Tag>
          ) : null}
          </div>
          <Paragraph className={styles.appDesc} ellipsis={{ rows: 3 }}>
            {app.description}
          </Paragraph>
          <div className={styles.appMeta}>
            <span className={styles.author}>{app.createdByName || '未知'}</span>
            <span className={styles.time}>发布时间 {new Date(app.createdAt).toLocaleDateString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }).replace(/\//g, '-')}</span>
          </div>
        </div>
        <div className={styles.cardFooter}>
          <Button
            type="primary"
            icon={<PlusOutlined />}
            className={styles.addBtn}
            onClick={(e) => handleAddToWorkspace(app, e)}
          >
            添加到工作区
          </Button>
        </div>
      </Card>
    </Col>
  )

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <Title level={4}>应用广场</Title>
      </div>

      <div className={styles.filterBar}>
        <Tabs activeKey={activeTab} onChange={setActiveTab} className={styles.tabs}>
          {categories.map(cat => (
            <TabPane tab={cat.label} key={cat.key} />
          ))}
        </Tabs>
        <Search
          placeholder="搜索"
          allowClear
          className={styles.searchInput}
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          onSearch={(value) => {
            message.info(`搜索: ${value}`)
          }}
        />
      </div>

      <Spin spinning={loading}>
        {apps?.length > 0 ? (
          <>
            <Row gutter={[16, 16]} className={styles.appList}>
              {apps.map(renderAppCard)}
            </Row>
            <div className={styles.pagination}>
              <Pagination
                current={pagination.current}
                pageSize={pagination.pageSize}
                total={pagination.total}
                onChange={(page, size) => {
                  setPagination(prev => ({ ...prev, current: page, pageSize: size || 12 }))
                  fetchApps()
                }}
                showSizeChanger
                showTotal={(total) => `共 ${total} 个应用`}
              />
            </div>
          </>
        ) : (
          <div className={styles.empty}>
            <Text>暂无应用</Text>
          </div>
        )}
      </Spin>

      {/* 安装确认弹窗 */}
      <Modal
        title="安装应用"
        open={isInstallModalOpen}
        onCancel={() => {
          setIsInstallModalOpen(false)
          setSelectedApp(null)
        }}
        onOk={confirmInstall}
        okText="安装"
        cancelText="取消"
      >
        <p>确定要安装 "{selectedApp?.name}" 吗？</p>
      </Modal>
    </div>
  )
}

export default AppMarket
