import React, { useState, useEffect } from 'react'
import { Card, Table, Tag, Button, Space, Modal, Form, Input, Select, InputNumber, message, Divider, Switch, Row, Col } from 'antd'
import { PlusOutlined, SendOutlined, DeleteOutlined, DragOutlined } from '@ant-design/icons'
import { inspectionApi, routeStatusLabels, frequencyLabels, type RouteSummary, type CreateRouteRequest, type CreateCheckpointRequest } from '@/services/inspectionApi'
import { equipmentApi, type Equipment } from '@/services/equipmentApi'
import styles from './InspectionRouteList.module.css'

const InspectionRouteList: React.FC = () => {
  const [routes, setRoutes] = useState<RouteSummary[]>([])
  const [loading, setLoading] = useState(true)
  const [createVisible, setCreateVisible] = useState(false)
  const [form] = Form.useForm()

  // 检查点状态
  const [checkpoints, setCheckpoints] = useState<CreateCheckpointRequest[]>([])
  const [equipmentList, setEquipmentList] = useState<Equipment[]>([])
  const [equipmentLoading, setEquipmentLoading] = useState(false)

  const fetchRoutes = async () => {
    try {
      setLoading(true)
      const data = await inspectionApi.getRoutes()
      setRoutes(Array.isArray(data) ? data : [])
    } catch {
      message.error('加载巡检路线失败')
    } finally {
      setLoading(false)
    }
  }

  const fetchEquipment = async () => {
    try {
      setEquipmentLoading(true)
      const data = await equipmentApi.list()
      setEquipmentList(Array.isArray(data) ? data : [])
    } catch {
      message.error('加载设备列表失败')
    } finally {
      setEquipmentLoading(false)
    }
  }

  useEffect(() => { fetchRoutes() }, [])

  const handleOpenCreate = () => {
    setCheckpoints([])
    form.resetFields()
    setCreateVisible(true)
    if (equipmentList.length === 0) {
      fetchEquipment()
    }
  }

  const handlePublish = async (id: string) => {
    try {
      await inspectionApi.publishRoute(id)
      message.success('发布成功')
      fetchRoutes()
    } catch {
      message.error('发布失败')
    }
  }

  const handleAddCheckpoint = () => {
    const newCheckpoint: CreateCheckpointRequest = {
      sequence: checkpoints.length + 1,
      requiresPhoto: false,
    }
    setCheckpoints([...checkpoints, newCheckpoint])
  }

  const handleRemoveCheckpoint = (index: number) => {
    const updated = checkpoints.filter((_, i) => i !== index).map((cp, i) => ({
      ...cp,
      sequence: i + 1,
    }))
    setCheckpoints(updated)
  }

  const handleCheckpointChange = (index: number, field: string, value: unknown) => {
    const updated = [...checkpoints]
    updated[index] = { ...updated[index], [field]: value }
    // 当选择设备时自动填充设备信息
    if (field === 'equipmentId' && typeof value === 'string') {
      const eq = equipmentList.find(e => e.id === value)
      if (eq) {
        updated[index] = {
          ...updated[index],
          equipmentId: eq.id,
          equipmentCode: eq.equipmentCode,
          equipmentName: eq.name,
          location: eq.location,
        }
      }
    }
    setCheckpoints(updated)
  }

  const handleCreate = async () => {
    try {
      const values = await form.validateFields()
      if (checkpoints.length === 0) {
        message.warning('请至少添加一个检查点')
        return
      }
      const req: CreateRouteRequest = {
        name: values.name,
        routeCode: values.routeCode,
        description: values.description,
        frequency: values.frequency,
        estimatedDurationMinutes: values.estimatedDurationMinutes,
        checkpoints: checkpoints.map((cp, i) => ({
          ...cp,
          sequence: i + 1,
        })),
      }
      await inspectionApi.createRoute(req)
      message.success('创建成功')
      setCreateVisible(false)
      form.resetFields()
      setCheckpoints([])
      fetchRoutes()
    } catch {
      // form validation error
    }
  }

  const columns = [
    { title: '路线名称', dataIndex: 'name', key: 'name' },
    { title: '路线编码', dataIndex: 'routeCode', key: 'routeCode' },
    { title: '频率', dataIndex: 'frequency', key: 'frequency',
      render: (v: string) => frequencyLabels[v] || v },
    { title: '检查点数', dataIndex: 'checkpointCount', key: 'checkpointCount' },
    { title: '状态', dataIndex: 'status', key: 'status',
      render: (v: string) => {
        const colorMap: Record<string, string> = { DRAFT: 'default', PUBLISHED: 'green', DISABLED: 'red' }
        return <Tag color={colorMap[v]}>{routeStatusLabels[v] || v}</Tag>
      }
    },
    { title: '预计时长(分)', dataIndex: 'estimatedDurationMinutes', key: 'duration' },
    { title: '操作', key: 'action',
      render: (_: unknown, record: RouteSummary) => (
        <Space>
          {record.status === 'DRAFT' && (
            <Button type="link" size="small" onClick={() => handlePublish(record.id)}>
              发布
            </Button>
          )}
          <Button type="link" size="small" href={`/inspection/routes/${record.id}`}>
            详情
          </Button>
        </Space>
      )
    },
  ]

  return (
    <div className={styles.container}>
      <Card title="巡检路线管理" extra={
        <Button type="primary" icon={<PlusOutlined />} onClick={handleOpenCreate}>
          新建路线
        </Button>
      }>
        <Table dataSource={routes} columns={columns} rowKey="id" loading={loading} />
      </Card>

      <Modal title="新建巡检路线" open={createVisible} onOk={handleCreate}
             onCancel={() => { setCreateVisible(false); form.resetFields(); setCheckpoints([]) }}
             width={720} okText="创建">
        <Form form={form} layout="vertical">
          <Row gutter={16}>
            <Col span={12}>
              <Form.Item name="name" label="路线名称" rules={[{ required: true, message: '请输入路线名称' }]}>
                <Input />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="routeCode" label="路线编码" rules={[{ required: true, message: '请输入路线编码' }]}>
                <Input />
              </Form.Item>
            </Col>
          </Row>
          <Row gutter={16}>
            <Col span={12}>
              <Form.Item name="frequency" label="巡检频率">
                <Select options={[
                  { value: 'DAILY', label: '每日' },
                  { value: 'WEEKLY', label: '每周' },
                  { value: 'BIWEEKLY', label: '每两周' },
                  { value: 'MONTHLY', label: '每月' },
                ]} />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="estimatedDurationMinutes" label="预计时长(分钟)">
                <InputNumber min={1} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item name="description" label="描述">
            <Input.TextArea rows={2} />
          </Form.Item>
        </Form>

        <Divider orientation="left" style={{ marginTop: 8 }}>
          检查点配置 ({checkpoints.length})
        </Divider>

        <div className={styles.checkpointSection}>
          {checkpoints.map((cp, index) => (
            <div key={index} className={styles.checkpointCard}>
              <div className={styles.checkpointHeader}>
                <span className={styles.checkpointSeq}>
                  <DragOutlined style={{ marginRight: 6, color: 'var(--text-tertiary)' }} />
                  第 {index + 1} 站
                </span>
                <Button type="text" danger size="small" icon={<DeleteOutlined />}
                        onClick={() => handleRemoveCheckpoint(index)} />
              </div>
              <Row gutter={12}>
                <Col span={12}>
                  <div className={styles.fieldLabel}>关联设备</div>
                  <Select
                    value={cp.equipmentId}
                    placeholder="选择设备"
                    loading={equipmentLoading}
                    showSearch
                    optionFilterProp="label"
                    style={{ width: '100%' }}
                    onChange={(val) => handleCheckpointChange(index, 'equipmentId', val)}
                    options={equipmentList.map(eq => ({
                      value: eq.id,
                      label: `${eq.name}${eq.equipmentCode ? ` (${eq.equipmentCode})` : ''}`,
                    }))}
                  />
                </Col>
                <Col span={12}>
                  <div className={styles.fieldLabel}>位置</div>
                  <Input
                    value={cp.location || ''}
                    placeholder="检查点位置"
                    onChange={(e) => handleCheckpointChange(index, 'location', e.target.value)}
                  />
                </Col>
              </Row>
              <Row gutter={12} style={{ marginTop: 8 }}>
                <Col span={12}>
                  <div className={styles.fieldLabel}>检查内容</div>
                  <Input
                    value={(cp.checkItems as { name: string }[] | undefined)?.[0]?.name || ''}
                    placeholder="如：温度、振动、外观"
                    onChange={(e) => handleCheckpointChange(index, 'checkItems', [{ name: e.target.value, type: 'TEXT' }])}
                  />
                </Col>
                <Col span={6}>
                  <div className={styles.fieldLabel}>拍照要求</div>
                  <Switch
                    checked={cp.requiresPhoto || false}
                    onChange={(val) => handleCheckpointChange(index, 'requiresPhoto', val)}
                  />
                </Col>
              </Row>
            </div>
          ))}

          <Button type="dashed" block icon={<PlusOutlined />}
                  onClick={handleAddCheckpoint}
                  className={styles.addCheckpointBtn}>
            添加检查点
          </Button>
        </div>
      </Modal>
    </div>
  )
}

export default InspectionRouteList
