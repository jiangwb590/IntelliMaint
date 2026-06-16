import React, { useState, useEffect } from 'react'
import { Modal, Steps, Button, Card, Typography, Space, Row, Col, Result } from 'antd'
import {
  RocketOutlined,
  ApiOutlined,
  DatabaseOutlined,
  AppstoreOutlined,
  CheckCircleOutlined,
  RightOutlined,
  PlayCircleOutlined,
} from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import styles from './QuickStartGuide.module.css'

const { Title, Text, Paragraph } = Typography
const { Step } = Steps

interface QuickStartGuideProps {
  visible: boolean
  onClose: () => void
  currentStep?: number
}

interface GuideStep {
  title: string
  description: string
  icon: React.ReactNode
  action: {
    text: string
    path?: string
    onClick?: () => void
  }
  completed: boolean
}

const QuickStartGuide: React.FC<QuickStartGuideProps> = ({
  visible,
  onClose,
  currentStep = 0,
}) => {
  const navigate = useNavigate()
  const [activeStep, setActiveStep] = useState(currentStep)
  const [completedSteps, setCompletedSteps] = useState<Set<number>>(new Set())

  // 从 localStorage 恢复进度
  useEffect(() => {
    const saved = localStorage.getItem('quickStartProgress')
    if (saved) {
      try {
        const progress = JSON.parse(saved)
        setCompletedSteps(new Set(progress.completedSteps || []))
        setActiveStep(progress.activeStep || 0)
      } catch (e) {
        console.error('Failed to parse quick start progress', e)
      }
    }
  }, [])

  // 保存进度到 localStorage
  const saveProgress = (step: number, completed: Set<number>) => {
    localStorage.setItem('quickStartProgress', JSON.stringify({
      activeStep: step,
      completedSteps: Array.from(completed),
    }))
  }

  const handleStepComplete = (stepIndex: number) => {
    const newCompleted = new Set(completedSteps)
    newCompleted.add(stepIndex)
    setCompletedSteps(newCompleted)
    
    const nextStep = stepIndex + 1
    setActiveStep(nextStep)
    saveProgress(nextStep, newCompleted)

    // 跳转到对应页面
    const step = steps[stepIndex]
    if (step.action.path) {
      navigate(step.action.path)
    }
    if (step.action.onClick) {
      step.action.onClick()
    }
    onClose()
  }

  const handleSkip = () => {
    localStorage.setItem('quickStartSkipped', 'true')
    onClose()
  }

  const handleReset = () => {
    setCompletedSteps(new Set())
    setActiveStep(0)
    saveProgress(0, new Set())
    localStorage.removeItem('quickStartSkipped')
  }

  const steps: GuideStep[] = [
    {
      title: '配置模型',
      description: '设置您的 AI 模型提供商和 API Key',
      icon: <ApiOutlined />,
      action: {
        text: '前往配置',
        path: '/settings',
      },
      completed: completedSteps.has(0),
    },
    {
      title: '创建知识库',
      description: '上传文档，构建您的知识库',
      icon: <DatabaseOutlined />,
      action: {
        text: '创建知识库',
        path: '/knowledge-base',
      },
      completed: completedSteps.has(1),
    },
    {
      title: '创建应用',
      description: '选择模板，快速创建您的第一个 AI 应用',
      icon: <AppstoreOutlined />,
      action: {
        text: '创建应用',
        path: '/my-apps',
      },
      completed: completedSteps.has(2),
    },
  ]

  const allCompleted = completedSteps.size === steps.length

  if (allCompleted) {
    return (
      <Modal
        open={visible}
        onCancel={onClose}
        footer={null}
        width={500}
        centered
      >
        <Result
          status="success"
          title="快速开始完成！"
          subTitle="您已完成所有新手引导步骤，现在可以开始探索更多功能了"
          extra={[
            <Button key="explore" type="primary" onClick={() => navigate('/apps')}>
              开始使用
            </Button>,
            <Button key="reset" onClick={handleReset}>
              重新引导
            </Button>,
          ]}
        />
      </Modal>
    )
  }

  return (
    <Modal
      open={visible}
      onCancel={onClose}
      footer={null}
      width={700}
      centered
      className={styles.guideModal}
      title={
        <Space>
          <RocketOutlined />
          <span>快速开始</span>
        </Space>
      }
    >
      <div className={styles.guideContent}>
        <Steps current={activeStep} className={styles.steps}>
          {steps.map((step, index) => (
            <Step
              key={index}
              title={step.title}
              icon={completedSteps.has(index) ? <CheckCircleOutlined /> : step.icon}
              className={completedSteps.has(index) ? styles.completedStep : ''}
            />
          ))}
        </Steps>

        <div className={styles.stepDetails}>
          {steps.map((step, index) => (
            <div
              key={index}
              className={`${styles.stepCard} ${activeStep === index ? styles.active : ''} ${completedSteps.has(index) ? styles.completed : ''}`}
            >
              <Card hoverable={activeStep === index}>
                <div className={styles.stepCardInner}>
                  <div className={styles.stepIcon}>{step.icon}</div>
                  <div className={styles.stepInfo}>
                    <Title level={4}>{step.title}</Title>
                    <Text type="secondary">{step.description}</Text>
                  </div>
                  {completedSteps.has(index) ? (
                    <div className={styles.stepStatus}>
                      <CheckCircleOutlined className={styles.completedIcon} />
                      <Text type="success">已完成</Text>
                    </div>
                  ) : activeStep === index ? (
                    <Button
                      type="primary"
                      icon={<RightOutlined />}
                      onClick={() => handleStepComplete(index)}
                    >
                      {step.action.text}
                    </Button>
                  ) : (
                    <Text type="secondary">待完成</Text>
                  )}
                </div>
              </Card>
            </div>
          ))}
        </div>

        <div className={styles.guideFooter}>
          <Text type="secondary">
            已完成 {completedSteps.size}/{steps.length} 步
          </Text>
          <Button type="link" onClick={handleSkip}>
            跳过引导
          </Button>
        </div>
      </div>
    </Modal>
  )
}

export default QuickStartGuide
