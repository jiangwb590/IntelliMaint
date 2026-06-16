import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@/test/test-utils'
import Login from '@/pages/Login'

// Mock dependencies
vi.mock('@/store/authStore', () => ({
  useAuthStore: vi.fn(() => ({
    login: vi.fn(),
    register: vi.fn(),
    isLoading: false,
    isAuthenticated: false,
  })),
}))

vi.mock('@/services/authApi', () => ({
  authApi: {
    login: vi.fn(),
    getGithubAuthorizeUrl: vi.fn(() => Promise.resolve('https://github.com/login/oauth/authorize')),
  },
}))

vi.mock('react-router-dom', async (importOriginal) => {
  const actual = await importOriginal<typeof import('react-router-dom')>()
  return {
    ...actual,
    useNavigate: () => vi.fn(),
  }
})

describe('Login page', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('should render login form', () => {
    render(<Login />)

    expect(screen.getByPlaceholderText(/登录账号/)).toBeInTheDocument()
    expect(screen.getByPlaceholderText(/账号密码/)).toBeInTheDocument()
  })

  it('should render GitHub OAuth button', () => {
    render(<Login />)
    expect(screen.getByRole('button', { name: /github/i })).toBeInTheDocument()
  })

  it('should show tab for switching between login and register', () => {
    render(<Login />)
    expect(screen.getByText('登录')).toBeInTheDocument()
    expect(screen.getByText('注册')).toBeInTheDocument()
  })
})
