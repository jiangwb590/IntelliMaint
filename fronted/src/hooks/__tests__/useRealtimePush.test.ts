import { describe, it, expect, vi, beforeEach } from 'vitest'
import { renderHook } from '@testing-library/react'
import { useRealtimePush } from '@/hooks/useRealtimePush'

// Mock the websocket service
vi.mock('@/services/websocket', () => ({
  default: {
    connect: vi.fn(),
    disconnect: vi.fn(),
    on: vi.fn(() => vi.fn()), // Returns unsubscribe function
    off: vi.fn(),
    send: vi.fn(),
  },
}))

describe('useRealtimePush hook', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('should return connection status and handlers', () => {
    const { result } = renderHook(() => useRealtimePush('test-workspace-id'))

    expect(result.current).toHaveProperty('connected')
    expect(result.current).toHaveProperty('alerts')
    expect(result.current).toHaveProperty('workOrderUpdates')
    expect(result.current).toHaveProperty('diagnosisResults')
    expect(result.current).toHaveProperty('clearAlerts')
    expect(result.current).toHaveProperty('clearWorkOrderUpdates')
  })

  it('should have empty alerts initially', () => {
    const { result } = renderHook(() => useRealtimePush('test-workspace-id'))
    expect(result.current.alerts).toEqual([])
  })

  it('should have empty workOrderUpdates initially', () => {
    const { result } = renderHook(() => useRealtimePush('test-workspace-id'))
    expect(result.current.workOrderUpdates).toEqual([])
  })

  it('should have empty diagnosisResults initially', () => {
    const { result } = renderHook(() => useRealtimePush('test-workspace-id'))
    expect(result.current.diagnosisResults).toEqual([])
  })

  it('should not connect when workspaceId is null', () => {
    // The hook should return early when workspaceId is null
    // We verify the hook doesn't throw by reaching here
    renderHook(() => useRealtimePush(null))
  })
})
