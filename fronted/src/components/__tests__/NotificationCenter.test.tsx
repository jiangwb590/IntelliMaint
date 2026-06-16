import React from 'react'
import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BrowserRouter } from 'react-router-dom'

vi.mock('@/services/taskNotificationApi', () => ({
  taskNotificationApi: {
    list: vi.fn().mockResolvedValue([]),
    markRead: vi.fn().mockResolvedValue(undefined),
    markReadAll: vi.fn().mockResolvedValue(0),
  },
}))

vi.mock('antd', () => {
  const MockListMeta = ({ title, description }: any) => (
    <div>{title}{description}</div>
  )
  const MockListItem = ({ children, actions }: any) => (
    <div data-testid="list-item">
      {children}
      {actions?.filter(Boolean).map((a: any, i: number) => <div key={i}>{a}</div>)}
    </div>
  )
  MockListItem.Meta = MockListMeta
  const MockList = ({ dataSource, renderItem, locale, loading }: any) => (
    <div data-testid="list">
      {loading && <div>Loading...</div>}
      {dataSource.length === 0 ? (locale?.emptyText || 'No data') : dataSource.map((item: any, i: number) => <div key={item.id || i}>{renderItem?.(item)}</div>)}
    </div>
  )
  MockList.Item = MockListItem

  return {
    Badge: ({ children, count }: any) => <div data-testid="badge" data-count={count}>{children}</div>,
    Button: ({ children, onClick, loading }: any) => <button onClick={onClick} disabled={loading}>{children}</button>,
    Drawer: ({ open, children, title, extra, onClose }: any) => open ? (
      <div data-testid="drawer">
        <div>{title}</div><div>{extra}</div>{children}
        <button data-testid="drawer-close" onClick={onClose}>Close</button>
      </div>
    ) : null,
    List: MockList,
    Tag: ({ children, color }: any) => <span data-color={color}>{children}</span>,
    Space: ({ children }: any) => <div>{children}</div>,
    Typography: {
      Paragraph: ({ children }: any) => <p>{children}</p>,
      Text: ({ children }: any) => <span>{children}</span>,
    },
    message: {
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn(),
      info: vi.fn(),
    },
  }
})

vi.mock('@ant-design/icons', () => ({
  BellOutlined: () => <span>Bell</span>,
}))

import { taskNotificationApi } from '@/services/taskNotificationApi'
import NotificationCenter from '../NotificationCenter'

const renderWithRouter = (ui: React.ReactElement) => render(<BrowserRouter>{ui}</BrowserRouter>)

const mockNotifications = [
  {
    id: 'n1', taskId: 't1', caseId: 'c1', receiver: 'u1',
    title: '设备告警', content: 'CNC-001 温度超标',
    level: 'CRITICAL', notificationType: 'TASK_CREATED',
    readFlag: false, createdAt: '2026-04-20T10:00:00',
  },
  {
    id: 'n2', taskId: 't2', caseId: 'c2', receiver: 'u1',
    title: '工单临期', content: '维修工单即将到期',
    level: 'WARNING', notificationType: 'TASK_DUE_SOON',
    readFlag: true, createdAt: '2026-04-19T14:00:00',
  },
]

describe('NotificationCenter', () => {
  beforeEach(() => { vi.clearAllMocks() })

  it('should render bell button with badge wrapper', () => {
    vi.mocked(taskNotificationApi.list).mockResolvedValue([])
    renderWithRouter(<NotificationCenter />)
    expect(screen.getByRole('button')).toBeInTheDocument()
    expect(screen.getByTestId('badge')).toBeInTheDocument()
  })

  it('should load notifications on mount', () => {
    vi.mocked(taskNotificationApi.list).mockResolvedValue([])
    renderWithRouter(<NotificationCenter />)
    expect(taskNotificationApi.list).toHaveBeenCalled()
  })

  it('should open drawer on bell click', async () => {
    vi.mocked(taskNotificationApi.list).mockResolvedValue(mockNotifications)
    renderWithRouter(<NotificationCenter />)
    await userEvent.click(screen.getByRole('button'))
    expect(screen.getByTestId('drawer')).toBeInTheDocument()
  })

  it('should display notifications in the drawer', async () => {
    vi.mocked(taskNotificationApi.list).mockResolvedValue(mockNotifications)
    renderWithRouter(<NotificationCenter />)
    await userEvent.click(screen.getByRole('button'))
    expect(screen.getByText('设备告警')).toBeInTheDocument()
    expect(screen.getByText('工单临期')).toBeInTheDocument()
  })

  it('should call markReadAll on click', async () => {
    vi.mocked(taskNotificationApi.list).mockResolvedValue(mockNotifications)
    vi.mocked(taskNotificationApi.markReadAll).mockResolvedValue(1)
    renderWithRouter(<NotificationCenter />)
    await userEvent.click(screen.getByRole('button'))
    const readAllBtn = screen.getByText('全部已读')
    await userEvent.click(readAllBtn)
    expect(taskNotificationApi.markReadAll).toHaveBeenCalled()
  })

  it('should close drawer when close button clicked', async () => {
    vi.mocked(taskNotificationApi.list).mockResolvedValue([])
    renderWithRouter(<NotificationCenter />)
    await userEvent.click(screen.getByRole('button'))
    expect(screen.getByTestId('drawer')).toBeInTheDocument()
    await userEvent.click(screen.getByTestId('drawer-close'))
    expect(screen.queryByTestId('drawer')).not.toBeInTheDocument()
  })
})
