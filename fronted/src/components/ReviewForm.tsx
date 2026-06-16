import React from 'react'
import { Modal, Form, Input, Select, Rate, message } from 'antd'

interface ReviewFormProps {
  visible: boolean
  caseId: string
  onClose: () => void
  onSubmit: (values: any) => Promise<void>
}

const ReviewForm: React.FC<ReviewFormProps> = ({ visible, caseId, onClose, onSubmit }) => {
  const [form] = Form.useForm()

  const handleSubmit = async () => {
    try {
      const values = await form.validateFields()
      await onSubmit(values)
      form.resetFields()
      onClose()
    } catch (error) {
      message.error('提交失败')
    }
  }

  return (
    <Modal
      title="案例复盘"
      open={visible}
      onOk={handleSubmit}
      onCancel={onClose}
      width={600}
    >
      <Form form={form} layout="vertical">
        <Form.Item name="rootCause" label="根因分析" rules={[{ required: true }]}>
          <Input.TextArea rows={3} placeholder="请描述故障根本原因" />
        </Form.Item>
        <Form.Item name="solution" label="解决方案" rules={[{ required: true }]}>
          <Input.TextArea rows={3} placeholder="请描述最终解决方案" />
        </Form.Item>
        <Form.Item name="preventiveMeasures" label="预防措施">
          <Input.TextArea rows={2} placeholder="如何避免类似问题再次发生" />
        </Form.Item>
        <Form.Item name="difficulty" label="处理难度" rules={[{ required: true }]}>
          <Rate />
        </Form.Item>
        <Form.Item name="category" label="问题分类">
          <Select>
            <Select.Option value="EQUIPMENT">设备故障</Select.Option>
            <Select.Option value="PROCESS">工艺问题</Select.Option>
            <Select.Option value="OPERATION">操作失误</Select.Option>
            <Select.Option value="ENVIRONMENT">环境因素</Select.Option>
          </Select>
        </Form.Item>
        <Form.Item name="lessonsLearned" label="经验总结">
          <Input.TextArea rows={2} placeholder="关键经验和教训" />
        </Form.Item>
      </Form>
    </Modal>
  )
}

export default ReviewForm
