import React, { useState, useEffect } from 'react'
import { Card, Table, Tag, Button, Space, Modal, Form, Input, Select, message } from 'antd'
import { PlusOutlined, DeleteOutlined } from '@ant-design/icons'
import {
  edgeApi, deviceTypeLabels, deviceStatusLabels, deviceStatusColors,
  type DeviceSummary, type CreateDeviceRequest
} from '@/services/edgeApi'
import styles from './EdgeDeviceList.module.css'

const EdgeDeviceList: React.FC = () => {
  const [devices, setDevices] = useState<DeviceSummary[]>([])
  const [loading, setLoading] = useState(true)
  const [createVisible, setCreateVisible] = useState(false)
  const [form] = Form.useForm()

  const fetchDevices = async () => {
    try {
      setLoading(true)
      const data = await edgeApi.getDevices()
      setDevices(Array.isArray(data) ? data : [])
    } catch {
      message.error('加载边缘设备失败')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { fetchDevices() }, [])

  const handleCreate = async () => {
    try {
      const values = await form.validateFields()
      const req: CreateDeviceRequest = {
        name: values.name,
        deviceCode: values.deviceCode,
        type: values.type,
        ipAddress: values.ipAddress,
        protocol: values.protocol,
        location: values.location,
        description: values.description,
      }
      await edgeApi.createDevice(req)
      message.success('设备注册成功')
      setCreateVisible(false)
      form.resetFields()
      fetchDevices()
    } catch {
      // validation error
    }
  }

  const handleDelete = async (id: string) => {
    Modal.confirm({
      title: '确认删除',
      content: '删除设备将同时删除其所有数据流，确定继续？',
      onOk: async () => {
        try {
          await edgeApi.deleteDevice(id)
          message.success('删除成功')
          fetchDevices()
        } catch {
          message.error('删除失败')
        }
      },
    })
  }

  const columns = [
    { title: '设备名称', dataIndex: 'name', key: 'name' },
    { title: '设备编码', dataIndex: 'deviceCode', key: 'deviceCode' },
    {
      title: '类型', dataIndex: 'type', key: 'type',
      render: (v: string) => deviceTypeLabels[v] || v,
    },
    {
      title: '状态', dataIndex: 'status', key: 'status',
      render: (v: string) => (
        <Tag color={deviceStatusColors[v]}>{deviceStatusLabels[v] || v}</Tag>
      ),
    },
    { title: 'IP地址', dataIndex: 'ipAddress', key: 'ipAddress' },
    { title: '协议', dataIndex: 'protocol', key: 'protocol' },
    { title: '数据流', dataIndex: 'streamCount', key: 'streamCount' },
    { title: '位置', dataIndex: 'location', key: 'location' },
    { title: '最后心跳', dataIndex: 'lastHeartbeatAt', key: 'lastHeartbeatAt' },
    {
      title: '操作', key: 'action',
      render: (_: unknown, record: DeviceSummary) => (
        <Space>
          <Button type="link" size="small" href={`/edge/devices/${record.id}`}>
            详情
          </Button>
          <Button type="link" size="small" danger icon={<DeleteOutlined />}
                  onClick={() => handleDelete(record.id)} />
        </Space>
      ),
    },
  ]

  return (
    <div className={styles.container}>
      <Card title="边缘设备管理" extra={
        <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateVisible(true)}>
          注册设备
        </Button>
      }>
        <Table dataSource={devices} columns={columns} rowKey="id" loading={loading} />
      </Card>

      <Modal title="注册边缘设备" open={createVisible} onOk={handleCreate}
             onCancel={() => { setCreateVisible(false); form.resetFields() }}
             width={600}>
        <Form form={form} layout="vertical">
          <Form.Item name="name" label="设备名称" rules={[{ required: true, message: '请输入设备名称' }]}>
            <Input />
          </Form.Item>
          <Form.Item name="deviceCode" label="设备编码" rules={[{ required: true, message: '请输入设备编码' }]}>
            <Input placeholder="如: EDGE-GW-001" />
          </Form.Item>
          <Form.Item name="type" label="设备类型">
            <Select options={Object.entries(deviceTypeLabels).map(([k, v]) => ({ value: k, label: v }))} />
          </Form.Item>
          <Form.Item name="ipAddress" label="IP地址">
            <Input placeholder="如: 192.168.1.100" />
          </Form.Item>
          <Form.Item name="protocol" label="通信协议">
            <Select options={[
              { value: 'MQTT', label: 'MQTT' },
              { value: 'OPC-UA', label: 'OPC-UA' },
              { value: 'MODBUS', label: 'Modbus' },
              { value: 'HTTP', label: 'HTTP' },
            ]} />
          </Form.Item>
          <Form.Item name="location" label="安装位置">
            <Input placeholder="如: 1号车间-A区" />
          </Form.Item>
          <Form.Item name="description" label="描述">
            <Input.TextArea rows={3} />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}

export default EdgeDeviceList
