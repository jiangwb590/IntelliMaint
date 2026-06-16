import React, { ReactElement } from 'react'
import { render, RenderOptions } from '@testing-library/react'
import { BrowserRouter, MemoryRouter } from 'react-router-dom'
import { ConfigProvider } from 'antd'
import zhCN from 'antd/locale/zh_CN'
import { useAuthStore } from '@/store/authStore'
import { createMockAuthState } from './mocks/stores'

// All providers wrapper
const AllProviders = ({ children, initialRoute }: { children: React.ReactNode; initialRoute?: string }) => {
  return (
    <ConfigProvider locale={zhCN}>
      {initialRoute ? (
        <MemoryRouter initialEntries={[initialRoute]}>
          {children}
        </MemoryRouter>
      ) : (
        <BrowserRouter>
          {children}
        </BrowserRouter>
      )}
    </ConfigProvider>
  )
}

interface RenderOptionsWithProviders extends Omit<RenderOptions, 'wrapper'> {
  initialRoute?: string
  authState?: { isAuthenticated?: boolean; token?: string | null; user?: any; workspaceId?: string | null }
}

// Custom render function that includes providers
const customRender = (
  ui: ReactElement,
  options?: RenderOptionsWithProviders
) => {
  const { initialRoute, authState, ...renderOptions } = options || {}

  // Set auth store state if provided
  if (authState !== undefined) {
    const mockState = createMockAuthState(authState)
    useAuthStore.setState({
      token: mockState.token,
      user: mockState.user,
      workspaceId: mockState.workspaceId,
      isAuthenticated: mockState.isAuthenticated,
      isLoading: mockState.isLoading,
    })
  }

  return render(ui, {
    wrapper: ({ children }) => <AllProviders initialRoute={initialRoute}>{children}</AllProviders>,
    ...renderOptions,
  })
}

// Reset all Zustand stores to initial state
export const resetAllStores = () => {
  useAuthStore.setState({
    token: null,
    user: null,
    workspaceId: null,
    isAuthenticated: false,
    isLoading: false,
  })
  localStorage.removeItem('auth-storage')
}

// Re-export everything
export * from '@testing-library/react'
export { customRender as render }
export { AllProviders }
