import React, { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { Card, Button, Spin, message, Typography, Space } from 'antd'
import { ArrowLeftOutlined } from '@ant-design/icons'
import AppStatistics from '@/components/AppStatistics'
import { appApi } from '@/services/appApi'
import type { App } from '@/types'

const { Title, Text } = Typography

const AppAnalytics: React.FC = () => {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [app, setApp] = useState<App | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    if (id) {
      fetchApp()
    }
  }, [id])

  const fetchApp = async () => {
    if (!id) return
    setLoading(true)
    try {
      const data = await appApi.getApp(id)
      setApp(data)
    } catch (error: any) {
      message.error('获取应用信息失败: ' + error.message)
    } finally {
      setLoading(false)
    }
  }

  if (loading) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', minHeight: '400px' }}>
        <Spin size="large" />
      </div>
    )
  }

  if (!app) {
    return (
      <Card>
        <Text type="secondary">应用不存在</Text>
      </Card>
    )
  }

  return (
    <div style={{ padding: '24px' }}>
      {/* 页面头部 */}
      <Card style={{ marginBottom: 16 }}>
        <Space>
          <Button 
            icon={<ArrowLeftOutlined />} 
            onClick={() => navigate(`/app/${id}`)}
          >
            返回应用
          </Button>
          <Title level={4} style={{ margin: 0 }}>
            {app.name} - 数据分析
          </Title>
        </Space>
      </Card>

      {/* 统计数据 */}
      <AppStatistics appId={id!} />
    </div>
  )
}

export default AppAnalytics