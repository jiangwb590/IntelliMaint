import React from 'react'
import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'

// Mock useNavigate
const mockNavigate = vi.fn()
vi.mock('react-router-dom', async () => {
  const actual = await vi.importActual('react-router-dom')
  return {
    ...actual,
    useNavigate: () => mockNavigate,
  }
})

// Mock antd - all component definitions must be inline since vi.mock is hoisted
vi.mock('antd', () => {
  const MockStep = ({ title, icon, ...props }: any) => (
    <div data-testid="step" data-title={title} {...props}>
      {title}
    </div>
  )
  const MockSteps = ({ children, current, ...props }: any) => (
    <div data-testid="steps" data-current={current} {...props}>
      {children}
    </div>
  )
  MockSteps.Step = MockStep

  return {
    Modal: ({ open, children, title, footer, onCancel, ...props }: any) => {
      if (!open) return null
      return (
        <div data-testid="modal" {...props}>
          <div data-testid="modal-title">{title}</div>
          {children}
        </div>
      )
    },
    Steps: MockSteps,
    Button: ({ children, onClick, type, icon, ...props }: any) => (
      <button onClick={onClick} data-type={type} {...props}>
        {children}
      </button>
    ),
    Card: ({ children, hoverable, ...props }: any) => (
      <div data-testid="card" {...props}>
        {children}
      </div>
    ),
    Typography: {
      Title: ({ children, level, ...props }: any) => {
        const Tag = `h${level}` as keyof JSX.IntrinsicElements
        return <Tag {...props}>{children}</Tag>
      },
      Text: ({ children, type, ...props }: any) => (
        <span data-type={type} {...props}>{children}</span>
      ),
      Paragraph: ({ children, ...props }: any) => <p {...props}>{children}</p>,
    },
    Space: ({ children, ...props }: any) => <div {...props}>{children}</div>,
    Row: ({ children, ...props }: any) => <div {...props}>{children}</div>,
    Col: ({ children, ...props }: any) => <div {...props}>{children}</div>,
    Result: ({ status, title, subTitle, extra, ...props }: any) => (
      <div data-testid="result" data-status={status} {...props}>
        <h1>{title}</h1>
        <p>{subTitle}</p>
        <div>{extra}</div>
      </div>
    ),
  }
})

// Mock icons - use importOriginal to auto-stub all icon exports
vi.mock('@ant-design/icons', async (importOriginal) => {
  const mod: any = await importOriginal()
  const stub = () => <span data-testid="icon" />
  const mocked: any = {}
  for (const key of Object.keys(mod)) {
    mocked[key] = stub
  }
  mocked.RocketOutlined = () => <span data-testid="rocket-icon" />
  mocked.ApiOutlined = () => <span data-testid="api-icon" />
  mocked.DatabaseOutlined = () => <span data-testid="database-icon" />
  mocked.AppstoreOutlined = () => <span data-testid="appstore-icon" />
  mocked.CheckCircleOutlined = () => <span data-testid="check-icon" />
  mocked.RightOutlined = () => <span data-testid="right-icon" />
  mocked.PlayCircleOutlined = () => <span data-testid="play-icon" />
  return mocked
})

import QuickStartGuide from '../QuickStartGuide'

const renderWithRouter = (component: React.ReactElement) => {
  return render(
    <MemoryRouter>
      {component}
    </MemoryRouter>
  )
}

describe('QuickStartGuide', () => {
  beforeEach(() => {
    localStorage.clear()
    mockNavigate.mockClear()
  })

  it('should render when visible is true', () => {
    renderWithRouter(<QuickStartGuide visible={true} onClose={() => {}} />)

    expect(screen.getByText('快速开始')).toBeInTheDocument()
  })

  it('should not render when visible is false', () => {
    renderWithRouter(<QuickStartGuide visible={false} onClose={() => {}} />)

    expect(screen.queryByText('快速开始')).not.toBeInTheDocument()
  })

  it('should display step titles', () => {
    renderWithRouter(<QuickStartGuide visible={true} onClose={() => {}} />)

    expect(screen.getAllByText('配置模型').length).toBeGreaterThan(0)
    expect(screen.getAllByText('创建知识库').length).toBeGreaterThan(0)
    expect(screen.getAllByText('创建应用').length).toBeGreaterThan(0)
  })

  it('should display step descriptions', () => {
    renderWithRouter(<QuickStartGuide visible={true} onClose={() => {}} />)

    expect(screen.getByText('设置您的 AI 模型提供商和 API Key')).toBeInTheDocument()
    expect(screen.getByText('上传文档，构建您的知识库')).toBeInTheDocument()
  })

  it('should have skip button', () => {
    renderWithRouter(<QuickStartGuide visible={true} onClose={() => {}} />)

    expect(screen.getByText('跳过引导')).toBeInTheDocument()
  })

  it('should save skipped state to localStorage', async () => {
    const onClose = vi.fn()
    renderWithRouter(<QuickStartGuide visible={true} onClose={onClose} />)

    const skipButton = screen.getByText('跳过引导')
    await userEvent.click(skipButton)

    expect(localStorage.getItem('quickStartSkipped')).toBe('true')
    expect(onClose).toHaveBeenCalled()
  })

  it('should show progress text', () => {
    renderWithRouter(<QuickStartGuide visible={true} onClose={() => {}} />)

    expect(screen.getByText(/已完成/)).toBeInTheDocument()
  })

  it('should show completion screen when all steps are done', () => {
    localStorage.setItem('quickStartProgress', JSON.stringify({
      activeStep: 3,
      completedSteps: [0, 1, 2],
    }))

    renderWithRouter(<QuickStartGuide visible={true} onClose={() => {}} />)

    expect(screen.getByText('快速开始完成！')).toBeInTheDocument()
  })

  it('should have reset button on completion screen', () => {
    localStorage.setItem('quickStartProgress', JSON.stringify({
      activeStep: 3,
      completedSteps: [0, 1, 2],
    }))

    renderWithRouter(<QuickStartGuide visible={true} onClose={() => {}} />)

    expect(screen.getByText('重新引导')).toBeInTheDocument()
  })

  it('should have start using button on completion screen', () => {
    localStorage.setItem('quickStartProgress', JSON.stringify({
      activeStep: 3,
      completedSteps: [0, 1, 2],
    }))

    renderWithRouter(<QuickStartGuide visible={true} onClose={() => {}} />)

    expect(screen.getByText('开始使用')).toBeInTheDocument()
  })

  it('should restore progress from localStorage', () => {
    localStorage.setItem('quickStartProgress', JSON.stringify({
      activeStep: 1,
      completedSteps: [0],
    }))

    renderWithRouter(<QuickStartGuide visible={true} onClose={() => {}} />)

    expect(screen.getByText('已完成')).toBeInTheDocument()
  })
})
