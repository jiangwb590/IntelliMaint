import { useState, useEffect, useCallback } from 'react'
import { Table, Button, Tag, Space, Modal, Form, Input, InputNumber, Row, Col, message, Popconfirm, Empty } from 'antd'
import { PlusOutlined, DeleteOutlined, SwapOutlined, UndoOutlined } from '@ant-design/icons'
import {
  schedulingApi,
  PartReservation,
  SparePartInfo,
  ReservationStatus,
  RESERVATION_STATUS_LABELS,
  RESERVATION_STATUS_COLORS
} from '../services/schedulingApi'
import styles from './PartReservationPanel.module.css'

interface PartReservationPanelProps {
  workOrderId: string
  editable?: boolean
}

export default function PartReservationPanel({ workOrderId, editable = true }: PartReservationPanelProps) {
  const [reservations, setReservations] = useState<PartReservation[]>([])
  const [loading, setLoading] = useState(false)
  const [addModalOpen, setAddModalOpen] = useState(false)
  const [useModalOpen, setUseModalOpen] = useState(false)
  const [returnModalOpen, setReturnModalOpen] = useState(false)
  const [selectedReservation, setSelectedReservation] = useState<PartReservation | null>(null)
  const [searchResults, setSearchResults] = useState<SparePartInfo[]>([])
  const [searching, setSearching] = useState(false)
  const [addForm] = Form.useForm()
  const [quantityForm] = Form.useForm()

  const loadReservations = useCallback(async () => {
    if (!workOrderId) return
    try {
      setLoading(true)
      const data = await schedulingApi.getWorkOrderParts(workOrderId)
      setReservations(data || [])
    } catch (e: any) {
      console.error('加载备件列表失败:', e)
    } finally {
      setLoading(false)
    }
  }, [workOrderId])

  useEffect(() => {
    loadReservations()
  }, [loadReservations])

  // 搜索备件
  const handleSearch = async (value: string) => {
    if (!value.trim()) {
      setSearchResults([])
      return
    }
    setSearching(true)
    try {
      const data = await schedulingApi.searchParts(value)
      setSearchResults(data || [])
    } catch {
      setSearchResults([])
    } finally {
      setSearching(false)
    }
  }

  // 预留备件
  const handleReserve = async () => {
    try {
      const values = await addForm.validateFields()
      await schedulingApi.reservePart(workOrderId, {
        partId: values.partId,
        partCode: values.partCode,
        partName: values.partName,
        partCategory: values.partCategory,
        quantity: values.quantity,
        unitPrice: values.unitPrice,
        reason: values.reason,
        reservedByName: values.reservedByName
      })
      message.success('备件预留成功')
      setAddModalOpen(false)
      addForm.resetFields()
      loadReservations()
    } catch (e: any) {
      if (e.message) message.error('预留失败: ' + e.message)
    }
  }

  // 使用备件
  const handleUse = async () => {
    if (!selectedReservation) return
    try {
      const values = await quantityForm.validateFields()
      await schedulingApi.usePart(selectedReservation.id, values.quantity)
      message.success('已记录使用')
      setUseModalOpen(false)
      quantityForm.resetFields()
      setSelectedReservation(null)
      loadReservations()
    } catch (e: any) {
      if (e.message) message.error('操作失败: ' + e.message)
    }
  }

  // 归还备件
  const handleReturn = async () => {
    if (!selectedReservation) return
    try {
      const values = await quantityForm.validateFields()
      await schedulingApi.returnPart(selectedReservation.id, values.quantity)
      message.success('已归还备件')
      setReturnModalOpen(false)
      quantityForm.resetFields()
      setSelectedReservation(null)
      loadReservations()
    } catch (e: any) {
      if (e.message) message.error('操作失败: ' + e.message)
    }
  }

  // 取消预留
  const handleCancel = async (reservationId: string) => {
    try {
      await schedulingApi.cancelPartReservation(reservationId)
      message.success('已取消预留')
      loadReservations()
    } catch (e: any) {
      message.error('取消失败: ' + e.message)
    }
  }

  // 选择搜索结果
  const selectPart = (part: SparePartInfo) => {
    addForm.setFieldsValue({
      partId: part.id,
      partCode: part.partCode,
      partName: part.partName,
      partCategory: part.category,
      unitPrice: part.unitPrice
    })
  }

  const columns = [
    {
      title: '备件编码',
      dataIndex: 'partCode',
      key: 'partCode',
      width: 100
    },
    {
      title: '备件名称',
      dataIndex: 'partName',
      key: 'partName',
      width: 150
    },
    {
      title: '预留数量',
      dataIndex: 'reservedQuantity',
      key: 'reservedQuantity',
      width: 80
    },
    {
      title: '已使用',
      dataIndex: 'usedQuantity',
      key: 'usedQuantity',
      width: 70
    },
    {
      title: '已归还',
      dataIndex: 'returnedQuantity',
      key: 'returnedQuantity',
      width: 70
    },
    {
      title: '单价',
      dataIndex: 'unitPrice',
      key: 'unitPrice',
      width: 80,
      render: (v: number | null) => v != null ? `¥${v.toFixed(2)}` : '-'
    },
    {
      title: '库存',
      dataIndex: 'stockStatus',
      key: 'stockStatus',
      width: 80,
      render: (v: string | null) => {
        const map: Record<string, { label: string; color: string }> = {
          CONFIRMED: { label: '确认', color: 'green' },
          PENDING: { label: '待确认', color: 'orange' },
          UNAVAILABLE: { label: '不足', color: 'red' }
        }
        const info = map[v || ''] || { label: '-', color: 'default' }
        return <Tag color={info.color}>{info.label}</Tag>
      }
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 90,
      render: (status: ReservationStatus) => (
        <Tag color={RESERVATION_STATUS_COLORS[status]}>
          {RESERVATION_STATUS_LABELS[status]}
        </Tag>
      )
    },
    ...(editable ? [{
      title: '操作',
      key: 'action',
      width: 160,
      render: (_: any, record: PartReservation) => (
        <Space size="small">
          {record.status === 'RESERVED' && (
            <>
              <Button type="link" size="small" icon={<SwapOutlined />}
                onClick={() => { setSelectedReservation(record); setUseModalOpen(true); quantityForm.setFieldValue('quantity', record.reservedQuantity) }}>
                使用
              </Button>
              <Popconfirm title="确定取消此预留？" onConfirm={() => handleCancel(record.id)}>
                <Button type="link" size="small" danger icon={<DeleteOutlined />}>取消</Button>
              </Popconfirm>
            </>
          )}
          {record.status === 'PARTIALLY_USED' && (
            <>
              <Button type="link" size="small" icon={<SwapOutlined />}
                onClick={() => { setSelectedReservation(record); setUseModalOpen(true) }}>
                使用
              </Button>
              <Button type="link" size="small" icon={<UndoOutlined />}
                onClick={() => { setSelectedReservation(record); setReturnModalOpen(true) }}>
                归还
              </Button>
            </>
          )}
          {record.status === 'USED' && (
            <Button type="link" size="small" icon={<UndoOutlined />}
              onClick={() => { setSelectedReservation(record); setReturnModalOpen(true) }}>
              归还
            </Button>
          )}
        </Space>
      )
    }] : [])
  ]

  // 计算总费用
  const totalCost = reservations
    .filter(r => r.status !== 'CANCELLED' && r.unitPrice != null)
    .reduce((sum, r) => sum + (r.unitPrice || 0) * (r.usedQuantity || 0), 0)

  return (
    <div className={styles.panel}>
      <div className={styles.header}>
        <span className={styles.costInfo}>
          备件费用: <strong>¥{totalCost.toFixed(2)}</strong>
          {' '}({reservations.filter(r => r.status !== 'CANCELLED').length} 项)
        </span>
        {editable && (
          <Button type="primary" size="small" icon={<PlusOutlined />}
            onClick={() => setAddModalOpen(true)}>
            添加备件
          </Button>
        )}
      </div>

      {reservations.length === 0 ? (
        <Empty description="暂无备件关联" image={Empty.PRESENTED_IMAGE_SIMPLE} />
      ) : (
        <Table
          columns={columns}
          dataSource={reservations}
          rowKey="id"
          size="small"
          loading={loading}
          pagination={false}
        />
      )}

      {/* 添加备件弹窗 */}
      <Modal
        title="添加备件"
        open={addModalOpen}
        onOk={handleReserve}
        onCancel={() => { setAddModalOpen(false); addForm.resetFields() }}
        width={600}
      >
        <div className={styles.searchSection}>
          <Input.Search
            placeholder="搜索备件名称/编码..."
            onSearch={handleSearch}
            loading={searching}
            enterButton
          />
          {searchResults.length > 0 && (
            <div className={styles.searchResults}>
              {searchResults.map(part => (
                <div key={part.id} className={styles.searchItem}
                  onClick={() => selectPart(part)}>
                  <span className={styles.partCode}>{part.partCode}</span>
                  <span className={styles.partName}>{part.partName}</span>
                  {part.category && <Tag>{part.category}</Tag>}
                </div>
              ))}
            </div>
          )}
        </div>
        <Form form={addForm} layout="vertical">
          <Form.Item name="partId" hidden><Input /></Form.Item>
          <Row gutter={8}>
            <Col span={8}>
              <Form.Item name="partCode" label="备件编码" rules={[{ required: true }]}>
                <Input placeholder="编码" />
              </Form.Item>
            </Col>
            <Col span={16}>
              <Form.Item name="partName" label="备件名称" rules={[{ required: true }]}>
                <Input placeholder="名称" />
              </Form.Item>
            </Col>
          </Row>
          <Row gutter={8}>
            <Col span={8}>
              <Form.Item name="partCategory" label="分类">
                <Input placeholder="分类" />
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="quantity" label="数量" rules={[{ required: true }]}>
                <InputNumber min={1} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="unitPrice" label="单价">
                <InputNumber min={0} precision={2} style={{ width: '100%' }} prefix="¥" />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item name="reason" label="预留原因">
            <Input placeholder="原因" />
          </Form.Item>
          <Form.Item name="reservedByName" label="预留人">
            <Input placeholder="姓名" />
          </Form.Item>
        </Form>
      </Modal>

      {/* 使用/归还数量弹窗 */}
      <Modal
        title={useModalOpen ? '记录使用' : '归还备件'}
        open={useModalOpen || returnModalOpen}
        onOk={useModalOpen ? handleUse : handleReturn}
        onCancel={() => { setUseModalOpen(false); setReturnModalOpen(false); quantityForm.resetFields(); setSelectedReservation(null) }}
      >
        {selectedReservation && (
          <div className={styles.qtyInfo}>
            <p>备件: <strong>{selectedReservation.partName}</strong> ({selectedReservation.partCode})</p>
            <p>预留: {selectedReservation.reservedQuantity} | 已使用: {selectedReservation.usedQuantity} | 已归还: {selectedReservation.returnedQuantity}</p>
          </div>
        )}
        <Form form={quantityForm} layout="vertical">
          <Form.Item name="quantity" label="数量" rules={[{ required: true, message: '请输入数量' }]}>
            <InputNumber min={1} style={{ width: '100%' }} />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}
