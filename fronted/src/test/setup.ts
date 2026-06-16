import '@testing-library/jest-dom'
import { cleanup } from '@testing-library/react'
import { afterEach, vi } from 'vitest'

// Cleanup after each test
afterEach(() => {
  cleanup()
})

// Mock CSS modules
vi.mock('*.module.css', () => {
  return new Proxy({}, {
    get: (_, prop) => {
      if (typeof prop === 'string') {
        return prop
      }
      return undefined
    }
  })
})

vi.mock('*.css', () => ({}))

// Mock localStorage
const localStorageMock = (() => {
  let store: Record<string, string> = {}
  return {
    getItem: vi.fn((key: string) => store[key] || null),
    setItem: vi.fn((key: string, value: string) => {
      store[key] = value
    }),
    removeItem: vi.fn((key: string) => {
      delete store[key]
    }),
    clear: vi.fn(() => {
      store = {}
    }),
  }
})()
Object.defineProperty(window, 'localStorage', { value: localStorageMock })

// Mock window.matchMedia
Object.defineProperty(window, 'matchMedia', {
  writable: true,
  value: vi.fn().mockImplementation((query) => ({
    matches: false,
    media: query,
    onchange: null,
    addListener: vi.fn(),
    removeListener: vi.fn(),
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    dispatchEvent: vi.fn(),
  })),
})

// Mock ResizeObserver
;(globalThis as any).ResizeObserver = vi.fn().mockImplementation(() => ({
  observe: vi.fn(),
  unobserve: vi.fn(),
  disconnect: vi.fn(),
}))

// Mock scrollTo
window.scrollTo = (() => {}) as any

// Create a proper mock CSSStyleDeclaration
const createMockStyle = (): CSSStyleDeclaration => {
  const style: Record<string, string> = {}
  return new Proxy(style, {
    get(target, prop) {
      if (prop === 'getPropertyValue') {
        return (name: string) => target[name] || ''
      }
      if (prop === 'setProperty') {
        return (name: string, value: string) => {
          target[name] = value
        }
      }
      if (prop === 'removeProperty') {
        return (name: string) => {
          const val = target[name]
          delete target[name]
          return val || ''
        }
      }
      return target[prop as string] || ''
    },
    set(target, prop, value) {
      target[prop as string] = value
      return true
    },
  }) as unknown as CSSStyleDeclaration
}

// Mock getComputedStyle for Ant Design
window.getComputedStyle = vi.fn().mockImplementation(() => {
  const style = createMockStyle()
  // Set some default values
  style.width = '0px'
  style.height = '0px'
  style.overflow = 'visible'
  style.position = 'static'
  style.display = 'block'
  style.visibility = 'visible'
  return style
})

// Suppress console errors
const originalError = console.error
console.error = (...args) => {
  const firstArg = args[0]
  if (typeof firstArg === 'string') {
    if (
      firstArg.includes('Warning:') ||
      firstArg.includes('antd') ||
      firstArg.includes('React Router')
    ) {
      return
    }
  }
  originalError.call(console, ...args)
}

// Mock Ant Design message and notification
vi.mock('antd', async (importOriginal) => {
  const actual = await importOriginal<typeof import('antd')>()
  return {
    ...actual,
    message: {
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn(),
      info: vi.fn(),
      loading: vi.fn(() => vi.fn()),
      destroy: vi.fn(),
    },
    notification: {
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn(),
      info: vi.fn(),
      open: vi.fn(),
      destroy: vi.fn(),
    },
    Modal: {
      confirm: vi.fn(),
      info: vi.fn(),
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn(),
    },
  }
})

// Mock WebSocket
class MockWebSocket {
  onopen: ((event: Event) => void) | null = null
  onclose: ((event: CloseEvent) => void) | null = null
  onmessage: ((event: MessageEvent) => void) | null = null
  onerror: ((event: Event) => void) | null = null
  readyState: number = WebSocket.OPEN
  url: string

  constructor(url: string) {
    this.url = url
    // Simulate immediate open
    setTimeout(() => {
      this.onopen?.(new Event('open'))
    }, 0)
  }

  send = vi.fn()

  close = vi.fn()
}

// eslint-disable-next-line no-extra-semi
;(globalThis as any).WebSocket = MockWebSocket as any
