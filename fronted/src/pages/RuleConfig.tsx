import React, { useState, useEffect } from 'react'
import { Card, Table, Button, Switch, Modal, Form, Input, Select, InputNumber, message, Space, Tag } from 'antd'
import { PlusOutlined, EditOutlined, DeleteOutlined } from '@ant-design/icons'
import { useAuthStore } from '@/store/authStore'
import { autoCaseRuleApi, AutoCaseRule } from '@/services/autoCaseRuleApi'

const RuleConfig: React.FC = () => {
  const { workspaceId } = useAuthStore()
  const [rules, setRules] = useState<AutoCaseRule[]>([])
  const [loading, setLoading] = useState(false)
  const [modalVisible, setModalVisible] = useState(false)
  const [editingRule, setEditingRule] = useState<AutoCaseRule | null>(null)
  const [form] = Form.useForm()

  useEffect(() => {
    loadRules()
  }, [workspaceId])

  const loadRules = async () => {
    setLoading(true)
    try {
      const data = await autoCaseRuleApi.list()
      setRules(data)
    } catch (error) {
      message.error('加载规则失败')
    } finally {
      setLoading(false)
    }
  }

  const handleAdd = () => {
    setEditingRule(null)
    form.resetFields()
    setModalVisible(true)
  }

  const handleEdit = (rule: AutoCaseRule) => {
    setEditingRule(rule)
    form.setFieldsValue(rule)
    setModalVisible(true)
  }

  const handleDelete = (id: string) => {
    Modal.confirm({
      title: '确认删除',
      content: '确定要删除这条规则吗？',
      onOk: async () => {
        try {
          await autoCaseRuleApi.delete(id)
          message.success('删除成功')
          loadRules()
        } catch (error) {
          message.error('删除失败')
        }
      }
    })
  }

  const handleToggle = async (id: string, enabled: boolean) => {
    try {
      const rule = rules.find(r => r.id === id)
      if (rule) {
        await autoCaseRuleApi.update(id, { ...rule, enabled })
        message.success(enabled ? '规则已启用' : '规则已禁用')
        loadRules()
      }
    } catch (error) {
      message.error('更新失败')
    }
  }

  const handleSubmit = async () => {
    try {
      const values = await form.validateFields()
      if (editingRule) {
        await autoCaseRuleApi.update(editingRule.id, values)
        message.success('更新成功')
      } else {
        await autoCaseRuleApi.create(values)
        message.success('创建成功')
      }
      setModalVisible(false)
      loadRules()
    } catch (error) {
      message.error('操作失败')
    }
  }

  const columns = [
    { title: '规则名称', dataIndex: 'ruleName', key: 'ruleName' },
    {
      title: '告警类型',
      dataIndex: 'alarmType',
      key: 'alarmType',
      render: (text: string) => <Tag>{text}</Tag>
    },
    {
      title: '严重程度',
      dataIndex: 'severity',
      key: 'severity',
      render: (text: string) => (
        <Tag color={text === 'HIGH' ? 'red' : text === 'MEDIUM' ? 'orange' : 'blue'}>{text}</Tag>
      )
    },
    {
      title: '优先级',
      dataIndex: 'priority',
      key: 'priority',
      render: (text: string) => (
        <Tag color={text === 'HIGH' ? 'red' : text === 'MEDIUM' ? 'orange' : 'default'}>{text}</Tag>
      )
    },
    {
      title: '状态',
      dataIndex: 'enabled',
      key: 'enabled',
      render: (enabled: boolean, record: AutoCaseRule) => (
        <Switch checked={enabled} onChange={(checked) => handleToggle(record.id, checked)} />
      )
    },
    {
      title: '操作',
      key: 'action',
      render: (_: any, record: AutoCaseRule) => (
        <Space>
          <Button type="link" icon={<EditOutlined />} onClick={() => handleEdit(record)}>编辑</Button>
          <Button type="link" danger icon={<DeleteOutlined />} onClick={() => handleDelete(record.id)}>删除</Button>
        </Space>
      )
    }
  ]

  return (
    <div style={{ padding: 24 }}>
      <Card
        title="自动建案规则配置"
        extra={<Button type="primary" icon={<PlusOutlined />} onClick={handleAdd}>新建规则</Button>}
      >
        <Table
          columns={columns}
          dataSource={rules}
          rowKey="id"
          loading={loading}
        />
      </Card>

      <Modal
        title={editingRule ? '编辑规则' : '新建规则'}
        open={modalVisible}
        onOk={handleSubmit}
        onCancel={() => setModalVisible(false)}
        width={600}
      >
        <Form form={form} layout="vertical">
          <Form.Item name="ruleName" label="规则名称" rules={[{ required: true }]}>
            <Input placeholder="请输入规则名称" />
          </Form.Item>
          <Form.Item name="alarmType" label="告警类型" rules={[{ required: true }]}>
            <Input placeholder="如：TEMPERATURE_HIGH" />
          </Form.Item>
          <Form.Item name="severity" label="严重程度" rules={[{ required: true }]}>
            <Select>
              <Select.Option value="HIGH">高</Select.Option>
              <Select.Option value="MEDIUM">中</Select.Option>
              <Select.Option value="LOW">低</Select.Option>
            </Select>
          </Form.Item>
          <Form.Item name="keywords" label="关键词">
            <Select mode="tags" placeholder="输入关键词后回车" />
          </Form.Item>
          <Form.Item name="priority" label="案例优先级" rules={[{ required: true }]}>
            <Select>
              <Select.Option value="HIGH">高</Select.Option>
              <Select.Option value="MEDIUM">中</Select.Option>
              <Select.Option value="LOW">低</Select.Option>
            </Select>
          </Form.Item>
          <Form.Item name="description" label="描述">
            <Input.TextArea rows={3} placeholder="规则描述" />
          </Form.Item>
          <Form.Item name="enabled" label="启用状态" valuePropName="checked" initialValue={true}>
            <Switch />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}

export default RuleConfig
