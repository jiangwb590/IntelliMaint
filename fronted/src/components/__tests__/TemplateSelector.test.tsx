import React from 'react'
import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'

// Mock antd - all inline since vi.mock is hoisted
vi.mock('antd', () => {
  const MockInput = ({ placeholder, onChange, value, ...props }: any) => (
    <input
      placeholder={placeholder}
      onChange={onChange}
      value={value}
      data-testid="input"
      {...props}
    />
  )
  MockInput.Search = ({ placeholder, onChange, value, ...props }: any) => (
    <input
      placeholder={placeholder}
      onChange={onChange}
      value={value}
      data-testid="search-input"
      {...props}
    />
  )
  MockInput.Group = ({ children, ...props }: any) => <div {...props}>{children}</div>

  const MockTabPane = ({ children, tab, ...props }: any) => (
    <div data-testid="tabpane" data-tab={tab} {...props}>{tab}{children}</div>
  )
  const MockTabs = ({ activeKey, onChange, children, ...props }: any) => (
    <div data-testid="tabs" {...props}>
      {React.Children.map(children, (child: any) => {
        if (child?.props?.tab) {
          return <button key={child.key} onClick={() => onChange?.(child.key)}>{child.props.tab}</button>
        }
        return child
      })}
    </div>
  )
  MockTabs.TabPane = MockTabPane

  return {
    Modal: ({ open, children, title, onCancel, okText, okButtonProps, ...props }: any) => {
      if (!open) return null
      return (
        <div data-testid="modal" {...props}>
          <div data-testid="modal-title">{title}</div>
          {children}
          <div data-testid="modal-footer">
            <button onClick={onCancel}>取消</button>
            <button disabled={okButtonProps?.disabled} data-testid="modal-ok">{okText || '确定'}</button>
          </div>
        </div>
      )
    },
    Input: MockInput,
    Row: ({ children, ...props }: any) => <div {...props}>{children}</div>,
    Col: ({ children, ...props }: any) => <div {...props}>{children}</div>,
    Tag: ({ children, color, icon, ...props }: any) => (
      <span data-color={color} {...props}>{icon}{children}</span>
    ),
    Card: ({ children, hoverable, onClick, className, ...props }: any) => (
      <div data-testid="card" onClick={onClick} className={className} {...props}>{children}</div>
    ),
    Typography: {
      Title: ({ children, level, ...props }: any) => {
        const Tag = `h${level}` as keyof JSX.IntrinsicElements
        return <Tag {...props}>{children}</Tag>
      },
      Text: ({ children, type, ...props }: any) => (
        <span data-type={type} {...props}>{children}</span>
      ),
      Paragraph: ({ children, ellipsis, ...props }: any) => <p {...props}>{children}</p>,
    },
    Tabs: MockTabs,
    Button: ({ children, onClick, disabled, type, ...props }: any) => (
      <button onClick={onClick} disabled={disabled} data-type={type} {...props}>{children}</button>
    ),
    Badge: ({ children, count, ...props }: any) => (
      <div data-count={count} {...props}>{children}</div>
    ),
    Empty: ({ description, ...props }: any) => (
      <div data-testid="empty" {...props}>{description}</div>
    ),
    Space: ({ children, ...props }: any) => <div {...props}>{children}</div>,
    Tooltip: ({ children, title, ...props }: any) => (
      <div data-testid="tooltip" title={title} {...props}>{children}</div>
    ),
  }
})

// Mock icons - auto-stub all exports
vi.mock('@ant-design/icons', async (importOriginal) => {
  const mod: any = await importOriginal()
  const stub = () => <span data-testid="icon" />
  const mocked: any = {}
  for (const key of Object.keys(mod)) {
    mocked[key] = stub
  }
  return mocked
})

import TemplateSelector from '../TemplateSelector'

describe('TemplateSelector', () => {
  const mockOnSelect = vi.fn()
  const mockOnCancel = vi.fn()

  beforeEach(() => {
    mockOnSelect.mockClear()
    mockOnCancel.mockClear()
  })

  it('should render when visible is true', () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    expect(screen.getByTestId('modal')).toBeInTheDocument()
  })

  it('should not render when visible is false', () => {
    render(
      <TemplateSelector
        visible={false}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    expect(screen.queryByTestId('modal')).not.toBeInTheDocument()
  })

  it('should have search input', () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    expect(screen.getByPlaceholderText('搜索模板...')).toBeInTheDocument()
  })

  it('should display template names', () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    expect(screen.getByText('智能客服助手')).toBeInTheDocument()
    expect(screen.getByText('文档分析助手')).toBeInTheDocument()
    expect(screen.getByText('代码助手')).toBeInTheDocument()
  })

  it('should display English names', () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    expect(screen.getByText('Customer Service Bot')).toBeInTheDocument()
    expect(screen.getByText('Code Assistant')).toBeInTheDocument()
  })

  it('should filter templates by search text', async () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    const searchInput = screen.getByPlaceholderText('搜索模板...')
    await userEvent.type(searchInput, '客服')
    expect(screen.getByText('智能客服助手')).toBeInTheDocument()
    expect(screen.queryByText('代码助手')).not.toBeInTheDocument()
  })

  it('should show empty state when no templates match', async () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    const searchInput = screen.getByPlaceholderText('搜索模板...')
    await userEvent.type(searchInput, '不存在的模板xyz123')
    expect(screen.getByText('未找到匹配的模板')).toBeInTheDocument()
  })

  it('should display recommended tag', () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    const recommendedTags = screen.getAllByText('推荐')
    expect(recommendedTags.length).toBeGreaterThan(0)
  })

  it('should display difficulty levels', () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    expect(screen.getAllByText('入门').length).toBeGreaterThan(0)
  })

  it('should have confirm button disabled initially', () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    const confirmButton = screen.getByTestId('modal-ok')
    expect(confirmButton).toBeDisabled()
  })

  it('should display category tabs', () => {
    render(
      <TemplateSelector
        visible={true}
        onSelect={mockOnSelect}
        onCancel={mockOnCancel}
      />
    )
    // TEMPLATE_CATEGORIES 中 'all' key 对应 '全部'
    expect(screen.getByText('全部')).toBeInTheDocument()
  })
})
