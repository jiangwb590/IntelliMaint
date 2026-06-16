import React, { useEffect, useMemo, useState } from 'react'
import { Badge, Button, Drawer, List, Space, Tag, Typography, message } from 'antd'
import { BellOutlined } from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import { taskNotificationApi, TaskNotification } from '@/services/taskNotificationApi'

const NotificationCenter: React.FC = () => {
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [loading, setLoading] = useState(false)
  const [items, setItems] = useState<TaskNotification[]>([])

  const unreadCount = useMemo(() => items.filter(item => !item.readFlag).length, [items])

  const loadNotifications = async (unreadOnly = false) => {
    setLoading(true)
    try {
      const list = await taskNotificationApi.list(unreadOnly)
      setItems(Array.isArray(list) ? list : [])
    } catch (e: any) {
      message.error(e?.message || '加载通知失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadNotifications(false)
  }, [])

  const handleRead = async (id: string) => {
    try {
      await taskNotificationApi.markRead(id)
      await loadNotifications(false)
    } catch (e: any) {
      message.error(e?.message || '标记已读失败')
    }
  }

  const handleReadAll = async () => {
    try {
      await taskNotificationApi.markReadAll()
      await loadNotifications(false)
      message.success('已全部标记已读')
    } catch (e: any) {
      message.error(e?.message || '全部已读失败')
    }
  }

  const goToCase = (item: TaskNotification) => {
 if (!item.caseId) return
 navigate(`/fault-command-center?caseId=${item.caseId}&taskId=${item.taskId || ''}`)
 setOpen(false)
 }

 const typeTagLabel = (type?: string) => {
    if (type === 'TASK_DUE_SOON') return '临期提醒'
    if (type === 'TASK_OVERDUE') return '超时提醒'
    if (type === 'TASK_ESCALATION') return '升级提醒'
 if (type === 'TASK_CREATED') return '新任务'
    return ''
  }

  return (
    <>
      <Badge count={unreadCount} size="small">
        <Button type="text" icon={<BellOutlined />} onClick={() => {
          setOpen(true)
          loadNotifications(false)
        }} />
      </Badge>

      <Drawer
        title="任务通知"
        placement="right"
        open={open}
        onClose={() => setOpen(false)}
        width={420}
        extra={
          <Space>
            <Button size="small" onClick={() => loadNotifications(true)}>仅看未读</Button>
            <Button size="small" type="primary" onClick={handleReadAll}>全部已读</Button>
          </Space>
        }
      >
        <List
          loading={loading}
          dataSource={items}
          locale={{ emptyText: '暂无通知' }}
          renderItem={(item) => (
            <List.Item
              actions={[
                !item.readFlag ? <Button key="read" type="link" onClick={() => handleRead(item.id)}>标记已读</Button> : null,
                <Button key="jump" type="link" onClick={() => goToCase(item)}>查看案例</Button>
              ].filter(Boolean) as React.ReactNode[]}
            >
              <List.Item.Meta
                title={
                  <Space>
                    <span>{item.title}</span>
                    {!item.readFlag && <Tag color="blue">未读</Tag>}
                    {item.level && <Tag>{item.level}</Tag>}
                    {typeTagLabel(item.notificationType) && <Tag color="gold">{typeTagLabel(item.notificationType)}</Tag>}
                  </Space>
                }
                description={
                  <>
                    <Typography.Paragraph style={{ marginBottom: 6 }}>
                      {item.content}
                    </Typography.Paragraph>
                    <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                      {item.createdAt || ''}
                    </Typography.Text>
                  </>
                }
              />
            </List.Item>
          )}
        />
      </Drawer>
    </>
  )
}

export default NotificationCenter
