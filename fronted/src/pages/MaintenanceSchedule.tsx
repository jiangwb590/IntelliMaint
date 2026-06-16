import React, { useEffect, useState, useCallback } from 'react'
import {
  Card, Row, Col, Button, Table, Tag, Space, Modal, Form, Input,
  Select, message, Drawer, Descriptions,
  Timeline, Statistic, Tabs, List, Avatar,
  Empty, Spin, Typography, Badge
} from 'antd'
import {
  CalendarOutlined, TeamOutlined, CheckCircleOutlined, ClockCircleOutlined,
  ScheduleOutlined, UserOutlined, PlayCircleOutlined, FileTextOutlined,
  ReloadOutlined, DatabaseOutlined, EyeOutlined, ExclamationCircleOutlined
} from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import dayjs from 'dayjs'
import {
  schedulingApi,
  MaintenanceTask,
  Technician,
  MaintenanceSchedule,
  WorkOrder,
  PRIORITY_LABELS,
  PRIORITY_COLORS,
  TASK_TYPE_LABELS,
  WORK_ORDER_STATUS_LABELS,
  WORK_ORDER_STATUS_COLORS
} from '@/services/schedulingApi'
import SlaCountdown from '@/components/SlaCountdown'
import styles from './MaintenanceSchedule.module.css'

const { Title, Text } = Typography
const { TabPane } = Tabs

const MaintenanceSchedulePage: React.FC = () => {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(false)
  const [tasks, setTasks] = useState<MaintenanceTask[]>([])
  const [technicians, setTechnicians] = useState<Technician[]>([])
  const [schedule, setSchedule] = useState<MaintenanceSchedule | null>(null)
  const [workOrders, setWorkOrders] = useState<WorkOrder[]>([])
  const [selectedTask, setSelectedTask] = useState<MaintenanceTask | null>(null)
  const [selectedWorkOrder, setSelectedWorkOrder] = useState<WorkOrder | null>(null)
  const [drawerVisible, setDrawerVisible] = useState(false)
  const [woDrawerVisible, setWoDrawerVisible] = useState(false)
  const [activeTab, setActiveTab] = useState('tasks')
  const [statistics, setStatistics] = useState<Record<string, any>>({})

  // 加载待排程任务
  const loadTasks = useCallback(async () => {
    try {
      const data = await schedulingApi.getPendingTasks()
      setTasks(data)
    } catch (error) {
      console.error('加载任务失败:', error)
    }
  }, [])

  // 加载技术人员
  const loadTechnicians = useCallback(async () => {
    try {
      const data = await schedulingApi.getTechnicians()
      setTechnicians(data)
    } catch (error) {
      console.error('加载技术人员失败:', error)
    }
  }, [])

  // 加载工单列表
  const loadWorkOrders = useCallback(async () => {
    try {
      const data = await schedulingApi.getWorkOrders()
      setWorkOrders(data)
    } catch (error) {
      console.error('加载工单失败:', error)
    }
  }, [])

  // 加载工单统计
  const loadStatistics = useCallback(async () => {
    try {
      const data = await schedulingApi.getWorkOrderStatistics()
      setStatistics(data)
    } catch (error) {
      console.error('加载统计失败:', error)
    }
  }, [])

  // 加载排程结果
  const loadSchedule = useCallback(async () => {
    try {
      const result = await schedulingApi.getLatestSchedule()
      setSchedule(result)
    } catch (error) {
      console.error('加载排程结果失败:', error)
    }
  }, [])

  // 初始化测试数据
  const handleInitTestData = async () => {
    setLoading(true)
    try {
      const result = await schedulingApi.initTestData()
      if (result.skipped) {
        message.info('测试数据已存在')
      } else {
        message.success(result.message)
      }
      // 刷新所有数据
      await Promise.all([loadTasks(), loadTechnicians(), loadWorkOrders(), loadStatistics()])
    } catch (error) {
      message.error('初始化测试数据失败')
    } finally {
      setLoading(false)
    }
  }

  // 刷新所有数据
  const refreshAll = useCallback(async () => {
    setLoading(true)
    try {
      await Promise.all([
        loadTasks(),
        loadTechnicians(),
        loadWorkOrders(),
        loadStatistics(),
        loadSchedule()
      ])
    } finally {
      setLoading(false)
    }
  }, [loadTasks, loadTechnicians, loadWorkOrders, loadStatistics, loadSchedule])

  useEffect(() => {
    // 先尝试加载数据，如果没有则提示初始化
    const init = async () => {
      setLoading(true)
      try {
        await Promise.all([
          loadTasks(),
          loadTechnicians(),
          loadWorkOrders(),
          loadStatistics(),
          loadSchedule()
        ])
      } finally {
        setLoading(false)
      }
    }
    init()
  }, [loadTasks, loadTechnicians, loadWorkOrders, loadStatistics, loadSchedule])

  // 执行智能排程
  const handleExecuteScheduling = async () => {
    if (tasks.length === 0) {
      message.warning('没有待排程的任务')
      return
    }
    
    const availableTechnicians = technicians.filter(t => t.status === 'AVAILABLE')
    if (availableTechnicians.length === 0) {
      message.warning('没有可用的技术人员')
      return
    }

    setLoading(true)
    try {
      const result = await schedulingApi.executeScheduling({
        tasks,
        technicians: availableTechnicians,
        parameters: {
          optimizationGoal: 'MAXIMIZE_PRIORITY',
          allowOvertime: true,
          maxOvertimeMinutes: 120,
          breakMinutesBetweenTasks: 15,
          considerSkillMatch: true,
          considerLocation: true
        }
      })
      setSchedule(result)
      message.success(`排程完成！已创建 ${result.items?.length || 0} 个工单`)
      setActiveTab('schedule')
      // 刷新所有数据
      await refreshAll()
    } catch (error) {
      message.error('排程失败，请重试')
    } finally {
      setLoading(false)
    }
  }

  // 任务表格列定义
  const taskColumns = [
    {
      title: '任务编码',
      dataIndex: 'code',
      key: 'code',
      width: 100
    },
    {
      title: '任务名称',
      dataIndex: 'name',
      key: 'name',
      width: 200
    },
    {
      title: '类型',
      dataIndex: 'type',
      key: 'type',
      width: 100,
      render: (type: string) => TASK_TYPE_LABELS[type as keyof typeof TASK_TYPE_LABELS] || type
    },
    {
      title: '优先级',
      dataIndex: 'priority',
      key: 'priority',
      width: 80,
      render: (priority: string) => (
        <Tag color={PRIORITY_COLORS[priority as keyof typeof PRIORITY_COLORS]}>
          {PRIORITY_LABELS[priority as keyof typeof PRIORITY_LABELS]}
        </Tag>
      )
    },
    {
      title: '设备',
      dataIndex: 'equipmentName',
      key: 'equipmentName',
      width: 150
    },
    {
      title: '位置',
      dataIndex: 'equipmentLocation',
      key: 'equipmentLocation',
      width: 120
    },
    {
      title: '预计工时',
      dataIndex: 'estimatedDurationMinutes',
      key: 'estimatedDurationMinutes',
      width: 100,
      render: (mins: number) => `${mins}分钟`
    },
    {
      title: '操作',
      key: 'action',
      width: 80,
      render: (_: any, record: MaintenanceTask) => (
        <Button type="link" size="small" onClick={() => { setSelectedTask(record); setDrawerVisible(true) }}>
          详情
        </Button>
      )
    }
  ]

  // 工单表格列定义
  const workOrderColumns = [
    {
      title: '工单号',
      dataIndex: 'orderNumber',
      key: 'orderNumber',
      width: 120
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 100,
      render: (status: string) => (
        <Tag color={WORK_ORDER_STATUS_COLORS[status as keyof typeof WORK_ORDER_STATUS_COLORS]}>
          {WORK_ORDER_STATUS_LABELS[status as keyof typeof WORK_ORDER_STATUS_LABELS]}
        </Tag>
      )
    },
    {
      title: 'SLA',
      key: 'sla',
      width: 140,
      render: (_: any, record: WorkOrder) => (
        <SlaCountdown
          slaStatus={record.slaStatus as any}
          slaDueTime={record.slaDueTime}
          slaRemainingMinutes={record.slaRemainingMinutes}
          slaDurationMinutes={record.slaDurationMinutes}
          compact
        />
      )
    },
    {
      title: '设备',
      dataIndex: 'equipmentName',
      key: 'equipmentName',
      width: 150
    },
    {
      title: '指派人员',
      dataIndex: 'assignedTechnicianName',
      key: 'assignedTechnicianName',
      width: 100,
      render: (name: string) => name || <Tag>未指派</Tag>
    },
    {
      title: '计划时间',
      key: 'plannedTime',
      width: 180,
      render: (_: any, record: WorkOrder) => {
        if (!record.plannedStartTime) return '-'
        return `${dayjs(record.plannedStartTime).format('MM-DD HH:mm')} ~ ${dayjs(record.plannedEndTime).format('HH:mm')}`
      }
    },
    {
      title: '操作',
      key: 'action',
      width: 160,
      render: (_: any, record: WorkOrder) => (
        <Space size="small">
          <Button type="link" size="small" icon={<EyeOutlined />}
            onClick={() => navigate(`/work-order/${record.id}`)}>
            详情
          </Button>
          {record.status === 'ASSIGNED' && (
            <Button type="link" size="small" onClick={() => handleStartWorkOrder(record.id)}>
              开始
            </Button>
          )}
          {record.status === 'IN_PROGRESS' && (
            <Button type="link" size="small" onClick={() => handleCompleteWorkOrder(record)}>
              完成
            </Button>
          )}
        </Space>
      )
    }
  ]

  // 开始工单
  const handleStartWorkOrder = async (woId: string) => {
    try {
      await schedulingApi.startWorkOrder(woId)
      message.success('工单已开始执行')
      refreshAll()
    } catch (error) {
      message.error('操作失败')
    }
  }

  // 完成工单
  const handleCompleteWorkOrder = (wo: WorkOrder) => {
    Modal.confirm({
      title: '完成工单',
      content: (
        <Form layout="vertical">
          <Form.Item label="维修结果">
            <Input.TextArea rows={3} placeholder="请描述维修结果..." id="result-desc" />
          </Form.Item>
          <Form.Item label="根本原因">
            <Input placeholder="故障根本原因" id="root-cause" />
          </Form.Item>
          <Form.Item label="解决方案">
            <Input.TextArea rows={2} placeholder="采取的解决方案..." id="solution" />
          </Form.Item>
        </Form>
      ),
      onOk: async () => {
        try {
          await schedulingApi.completeWorkOrder(wo.id, { successful: true })
          message.success('工单已完成')
          refreshAll()
        } catch (error) {
          message.error('操作失败')
        }
      }
    })
  }

  return (
    <div className={styles.container}>
      {/* 统计卡片 */}
      <Row gutter={16} style={{ marginBottom: 16 }}>
        <Col span={4}>
          <Card>
            <Statistic title="待排程任务" value={tasks.length} />
          </Card>
        </Col>
        <Col span={4}>
          <Card>
            <Statistic title="可用人员" value={technicians.filter(t => t.status === 'AVAILABLE').length} 
              suffix={`/ ${technicians.length}`} />
          </Card>
        </Col>
        <Col span={4}>
          <Card>
            <Statistic title="进行中工单" value={statistics.byStatus?.IN_PROGRESS || 0} />
          </Card>
        </Col>
        <Col span={4}>
          <Card>
            <Statistic title="今日完成" value={statistics.todayCompleted || 0} valueStyle={{ color: '#52c41a' }} />
          </Card>
        </Col>
        <Col span={4}>
          <Card>
            <Statistic title="已指派工单" value={statistics.byStatus?.ASSIGNED || 0} />
          </Card>
        </Col>
        <Col span={4}>
          <Card>
            <Space direction="vertical" style={{ width: '100%' }}>
              <Button type="primary" icon={<ScheduleOutlined />} onClick={handleExecuteScheduling} 
                loading={loading} block>
                执行智能排程
              </Button>
              <Space>
                <Button icon={<DatabaseOutlined />} onClick={handleInitTestData} size="small">
                  初始化数据
                </Button>
                <Button icon={<ReloadOutlined />} onClick={refreshAll} size="small">
                  刷新
                </Button>
              </Space>
            </Space>
          </Card>
        </Col>
      </Row>

      {/* 主内容区 */}
      <Card>
        <Tabs activeKey={activeTab} onChange={setActiveTab}>
          <TabPane tab={<span><CalendarOutlined />待排程任务 ({tasks.length})</span>} key="tasks">
            {tasks.length === 0 ? (
              <Empty description="暂无待排程任务，请点击「初始化数据」创建测试数据" />
            ) : (
              <Table
                columns={taskColumns}
                dataSource={tasks}
                rowKey="id"
                loading={loading}
                pagination={false}
              />
            )}
          </TabPane>

          <TabPane tab={<span><TeamOutlined />技术人员 ({technicians.length})</span>} key="technicians">
            {technicians.length === 0 ? (
              <Empty description="暂无技术人员，请点击「初始化数据」创建测试数据" />
            ) : (
              <Row gutter={[16, 16]}>
                {technicians.map(t => (
                  <Col span={6} key={t.id}>
                    <Card size="small" hoverable>
                      <Card.Meta
                        avatar={<Avatar icon={<UserOutlined />} style={{ 
                          backgroundColor: t.status === 'AVAILABLE' ? '#52c41a' : '#faad14' 
                        }} />}
                        title={t.name}
                        description={
                          <div>
                            <div><Text type="secondary">{t.team}</Text></div>
                            <div style={{ marginTop: 8 }}>
                              <Tag color={t.status === 'AVAILABLE' ? 'green' : 'orange'}>
                                {t.status === 'AVAILABLE' ? '空闲' : '忙碌'}
                              </Tag>
                              <Text type="secondary">效率: {((t.efficiencyFactor || 1) * 100).toFixed(0)}%</Text>
                            </div>
                            {t.skills && t.skills.length > 0 && (
                              <div style={{ marginTop: 8 }}>
                                {t.skills.slice(0, 3).map((s, i) => (
                                  <Tag key={i} style={{ marginBottom: 4, fontSize: 11 }}>{s.name}</Tag>
                                ))}
                              </div>
                            )}
                          </div>
                        }
                      />
                    </Card>
                  </Col>
                ))}
              </Row>
            )}
          </TabPane>

          <TabPane tab={<span><CheckCircleOutlined />排程结果</span>} key="schedule">
            {schedule ? (
              <>
                <Row gutter={16} style={{ marginBottom: 16 }}>
                  <Col span={6}>
                    <Statistic title="已排程任务" value={schedule.statistics?.scheduledTasks || 0} />
                  </Col>
                  <Col span={6}>
                    <Statistic title="未排程任务" value={schedule.statistics?.unscheduledTasks || 0} />
                  </Col>
                  <Col span={6}>
                    <Statistic title="资源利用率" value={((schedule.statistics?.averageUtilization || 0) * 100).toFixed(1)} suffix="%" />
                  </Col>
                  <Col span={6}>
                    <Statistic title="参与人员" value={schedule.statistics?.activeTechnicians || 0} />
                  </Col>
                </Row>

                <Title level={5}>排程时间线</Title>
                {schedule.items && schedule.items.length > 0 ? (
                  <Timeline
                    items={schedule.items.map(item => ({
                      color: item.priority === 'CRITICAL' ? 'red' : item.priority === 'HIGH' ? 'orange' : 'blue',
                      children: (
                        <div>
                          <div>
                            <Tag color={PRIORITY_COLORS[item.priority as keyof typeof PRIORITY_COLORS]}>
                              {PRIORITY_LABELS[item.priority as keyof typeof PRIORITY_LABELS]}
                            </Tag>
                            <Text strong>{item.taskName}</Text>
                          </div>
                          <div style={{ marginTop: 4 }}>
                            <Text type="secondary">
                              {dayjs(item.plannedStartTime).format('HH:mm')} - {dayjs(item.plannedEndTime).format('HH:mm')}
                            </Text>
                            <Text type="secondary" style={{ marginLeft: 16 }}>
                              负责人: {item.technicianName}
                            </Text>
                            <Text type="secondary" style={{ marginLeft: 16 }}>
                              位置: {item.location}
                            </Text>
                          </div>
                        </div>
                      )
                    }))}
                  />
                ) : (
                  <Empty description="暂无排程结果" />
                )}
              </>
            ) : (
              <Empty description="尚未执行排程，请点击上方「执行智能排程」按钮" />
            )}
          </TabPane>

          <TabPane tab={<span><FileTextOutlined />工单列表 ({workOrders.length})</span>} key="workorders">
            {workOrders.length === 0 ? (
              <Empty description="暂无工单" />
            ) : (
              <Table
                columns={workOrderColumns}
                dataSource={workOrders}
                rowKey="id"
                loading={loading}
                pagination={{ pageSize: 10 }}
              />
            )}
          </TabPane>
        </Tabs>
      </Card>

      {/* 任务详情抽屉 */}
      <Drawer
        title="任务详情"
        placement="right"
        width={500}
        onClose={() => setDrawerVisible(false)}
        open={drawerVisible}
      >
        {selectedTask && (
          <Descriptions column={1} bordered>
            <Descriptions.Item label="任务编码">{selectedTask.code}</Descriptions.Item>
            <Descriptions.Item label="任务名称">{selectedTask.name}</Descriptions.Item>
            <Descriptions.Item label="类型">
              {TASK_TYPE_LABELS[selectedTask.type as keyof typeof TASK_TYPE_LABELS]}
            </Descriptions.Item>
            <Descriptions.Item label="优先级">
              <Tag color={PRIORITY_COLORS[selectedTask.priority as keyof typeof PRIORITY_COLORS]}>
                {PRIORITY_LABELS[selectedTask.priority as keyof typeof PRIORITY_LABELS]}
              </Tag>
            </Descriptions.Item>
            <Descriptions.Item label="设备">{selectedTask.equipmentName}</Descriptions.Item>
            <Descriptions.Item label="位置">{selectedTask.equipmentLocation}</Descriptions.Item>
            <Descriptions.Item label="描述">{selectedTask.description}</Descriptions.Item>
            <Descriptions.Item label="预计工时">{selectedTask.estimatedDurationMinutes} 分钟</Descriptions.Item>
          </Descriptions>
        )}
      </Drawer>

      {/* 工单详情抽屉 */}
      <Drawer
        title="工单详情"
        placement="right"
        width={600}
        onClose={() => setWoDrawerVisible(false)}
        open={woDrawerVisible}
      >
        {selectedWorkOrder && (
          <Descriptions column={2} bordered>
            <Descriptions.Item label="工单号">{selectedWorkOrder.orderNumber}</Descriptions.Item>
            <Descriptions.Item label="状态">
              <Tag color={WORK_ORDER_STATUS_COLORS[selectedWorkOrder.status as keyof typeof WORK_ORDER_STATUS_COLORS]}>
                {WORK_ORDER_STATUS_LABELS[selectedWorkOrder.status as keyof typeof WORK_ORDER_STATUS_LABELS]}
              </Tag>
            </Descriptions.Item>
            <Descriptions.Item label="设备">{selectedWorkOrder.equipmentName}</Descriptions.Item>
            <Descriptions.Item label="位置">{selectedWorkOrder.equipmentLocation}</Descriptions.Item>
            <Descriptions.Item label="指派人员">{selectedWorkOrder.assignedTechnicianName || '未指派'}</Descriptions.Item>
            <Descriptions.Item label="优先级">
              <Tag color={PRIORITY_COLORS[selectedWorkOrder.priority as keyof typeof PRIORITY_COLORS]}>
                {PRIORITY_LABELS[selectedWorkOrder.priority as keyof typeof PRIORITY_LABELS]}
              </Tag>
            </Descriptions.Item>
            <Descriptions.Item label="计划时间" span={2}>
              {selectedWorkOrder.plannedStartTime 
                ? `${dayjs(selectedWorkOrder.plannedStartTime).format('YYYY-MM-DD HH:mm')} ~ ${dayjs(selectedWorkOrder.plannedEndTime).format('HH:mm')}`
                : '-'}
            </Descriptions.Item>
            <Descriptions.Item label="描述" span={2}>{selectedWorkOrder.description}</Descriptions.Item>
          </Descriptions>
        )}
      </Drawer>
    </div>
  )
}

export default MaintenanceSchedulePage