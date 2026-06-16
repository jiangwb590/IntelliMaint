import React, { useState } from 'react'
import {
  Steps,
  Button,
  Tag,
  Space,
  Typography,
  Progress,
  Upload,
  Input,
  message,
  Alert,
  Tooltip,
} from 'antd'
import {
  CheckOutlined,
  CameraOutlined,
  DashboardOutlined,
  ToolOutlined,
  ClockCircleOutlined,
  ExclamationCircleOutlined,
} from '@ant-design/icons'
import type { UploadChangeParam } from 'antd/es/upload'
import { faultCaseApi, SopStep } from '@/services/faultCaseApi'

const { Text, Paragraph } = Typography

interface Props {
  caseId: string
  steps: SopStep[]
  onStepsChange?: (steps: SopStep[]) => void
  readonly?: boolean
}

/** 关键路径进度 = Σ(已完成weight) / Σ(全部weight) * 100 */
function calcProgress(steps: SopStep[]): number {
  const totalWeight = steps.reduce((sum, s) => sum + (s.weight ?? 1), 0)
  if (totalWeight === 0) return 0
  const doneWeight = steps.reduce((sum, s) => sum + (s.done ? (s.weight ?? 1) : 0), 0)
  return Math.round((doneWeight / totalWeight) * 100)
}

/** 全部 mandatory 步骤是否完成 */
function allMandatoryDone(steps: SopStep[]): boolean {
  return steps.filter(s => s.mandatory).every(s => s.done)
}

const StructuredSopExecutor: React.FC<Props> = ({
  caseId,
  steps,
  onStepsChange,
  readonly = false,
}) => {
  // sensorValues: seq -> 当前输入值
  const [sensorValues, setSensorValues] = useState<Record<number, string>>({})
  const [saving, setSaving] = useState<Record<number, boolean>>({})

  const markDone = async (seq: number, extraMeta?: Partial<SopStep>) => {
    const next = steps.map(s =>
      s.seq === seq
        ? { ...s, done: true, doneAt: new Date().toISOString(), ...extraMeta }
        : s
    )
    setSaving(prev => ({ ...prev, [seq]: true }))
    try {
      await faultCaseApi.updateSopStep(caseId, { sopSteps: next, remark: `完成步骤 ${seq}` })
      onStepsChange?.(next)
    } catch {
      message.error('保存失败，请重试')
    } finally {
      setSaving(prev => ({ ...prev, [seq]: false }))
    }
  }

  const handleManualConfirm = (seq: number) => markDone(seq)

  const handlePhotoUpload = (seq: number, info: UploadChangeParam) => {
    if (info.file.status === 'done') {
      markDone(seq)
      message.success('照片上传成功，步骤已完成')
    } else if (info.file.status === 'error') {
      message.error('照片上传失败')
    }
  }

  const handleSensorConfirm = (seq: number) => {
    const val = sensorValues[seq]?.trim()
    if (!val) {
      message.warning('请先输入传感器读数')
      return
    }
    markDone(seq, { detail: `传感器读数: ${val}` })
    message.success('读数已记录，步骤完成')
  }

  const progress = calcProgress(steps)
  const mandatoryOk = allMandatoryDone(steps)

  /** 渲染单步骤的完成操作区 */
  const renderVerifyAction = (step: SopStep) => {
    if (readonly || step.done) return null

    const isSaving = saving[step.seq]
    const method = step.verificationMethod ?? 'MANUAL_CONFIRM'

    if (method === 'PHOTO_UPLOAD') {
      return (
        <Space direction="vertical" size={4} style={{ marginTop: 8 }}>
          <Upload
            accept="image/*"
            showUploadList={false}
            action="/api/v1/uploads/temp"
            onChange={info => handlePhotoUpload(step.seq, info)}
          >
            <Button
              size="small"
              icon={<CameraOutlined />}
              loading={isSaving}
            >
              上传完成照片
            </Button>
          </Upload>
        </Space>
      )
    }

    if (method === 'SENSOR_READING') {
      return (
        <Space style={{ marginTop: 8 }}>
          <Input
            size="small"
            placeholder="输入传感器读数"
            style={{ width: 160 }}
            value={sensorValues[step.seq] ?? ''}
            onChange={e =>
              setSensorValues(prev => ({ ...prev, [step.seq]: e.target.value }))
            }
            onPressEnter={() => handleSensorConfirm(step.seq)}
          />
          <Button
            size="small"
            type="primary"
            icon={<DashboardOutlined />}
            loading={isSaving}
            onClick={() => handleSensorConfirm(step.seq)}
          >
            确认读数
          </Button>
        </Space>
      )
    }

    // MANUAL_CONFIRM (default)
    return (
      <Button
        size="small"
        type="primary"
        icon={<CheckOutlined />}
        loading={isSaving}
        style={{ marginTop: 8 }}
        onClick={() => handleManualConfirm(step.seq)}
      >
        ✓ 确认完成
      </Button>
    )
  }

  /** 渲染单步骤内容 */
  const renderStepDescription = (step: SopStep) => (
    <div style={{ paddingBottom: 8 }}>
      {/* 详细说明 */}
      {step.detail && (
        <Paragraph
          style={{ color: '#8c8c8c', fontSize: 12, marginBottom: 4 }}
        >
          {step.detail}
        </Paragraph>
      )}

      {/* 工具清单 */}
      {step.toolRequired && step.toolRequired.length > 0 && (
        <Space wrap size={4} style={{ marginBottom: 4 }}>
          <ToolOutlined style={{ color: '#8c8c8c', fontSize: 12 }} />
          {step.toolRequired.map(tool => (
            <Tag key={tool} style={{ fontSize: 11 }}>
              {tool}
            </Tag>
          ))}
        </Space>
      )}

      {/* 预计耗时 */}
      {step.estimatedMinutes !== undefined && (
        <Space size={4} style={{ marginBottom: 4 }}>
          <ClockCircleOutlined style={{ color: '#8c8c8c', fontSize: 12 }} />
          <Text type="secondary" style={{ fontSize: 12 }}>
            预计 {step.estimatedMinutes} 分钟
          </Text>
        </Space>
      )}

      {/* 预期结果 */}
      {step.expectedResult && (
        <div style={{ marginBottom: 4 }}>
          <Text type="secondary" style={{ fontSize: 12 }}>
            预期结果：{step.expectedResult}
          </Text>
        </div>
      )}

      {/* 来源标签 */}
      {step.source && (
        <Tag color="geekblue" style={{ fontSize: 11, marginBottom: 4 }}>
          {step.source}
        </Tag>
      )}

      {/* 完成时间 */}
      {step.done && step.doneAt && (
        <div style={{ marginTop: 4 }}>
          <Text type="success" style={{ fontSize: 12 }}>
            ✓ 已完成 · {new Date(step.doneAt).toLocaleString()}
          </Text>
        </div>
      )}

      {/* 操作区 */}
      {renderVerifyAction(step)}
    </div>
  )

  /** 步骤标题（含关键步骤标记） */
  const renderStepTitle = (step: SopStep) => (
    <Space size={6}>
      <span>{step.action || step.text}</span>
      {step.mandatory && (
        <Tooltip title="关键步骤，必须完成">
          <Tag color="red" style={{ fontSize: 11 }}>
            <ExclamationCircleOutlined /> 关键步骤
          </Tag>
        </Tooltip>
      )}
    </Space>
  )

  if (!steps || steps.length === 0) {
    return (
      <div style={{ color: '#8c8c8c', padding: '8px 0' }}>暂无 SOP 步骤</div>
    )
  }

  return (
    <div>
      {/* 总体进度 */}
      <div style={{ marginBottom: 16 }}>
        <Space style={{ marginBottom: 4 }}>
          <Text strong>执行进度</Text>
          <Text type="secondary" style={{ fontSize: 12 }}>
            {steps.filter(s => s.done).length} / {steps.length} 步骤
          </Text>
        </Space>
        <Progress
          percent={progress}
          strokeColor={progress === 100 ? '#52c41a' : '#1677ff'}
          size="small"
        />
        {!readonly && !mandatoryOk && (
          <Alert
            message="存在未完成的关键步骤，提交前请确保所有关键步骤已完成"
            type="warning"
            showIcon
            style={{ marginTop: 8, fontSize: 12, padding: '4px 12px' }}
          />
        )}
      </div>

      {/* 步骤列表 */}
      <Steps
        direction="vertical"
        size="small"
        current={steps.findIndex(s => !s.done)}
        items={steps.map(step => ({
          key: step.seq,
          title: renderStepTitle(step),
          description: renderStepDescription(step),
          status: step.done
            ? 'finish'
            : steps.findIndex(s => !s.done) === steps.indexOf(step)
            ? 'process'
            : 'wait',
        }))}
      />
    </div>
  )
}

export default StructuredSopExecutor
