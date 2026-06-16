import React from 'react'
import { RouterProvider } from 'react-router-dom'
import { ConfigProvider, App as AntdApp, theme as antdTheme } from 'antd'
import zhCN from 'antd/locale/zh_CN'
import router from '@/router'
import { ThemeProvider, useTheme } from '@/contexts/ThemeContext'
import '@/styles/theme.css'
import 'antd/dist/reset.css'

// 主题配置组件
const ThemeConfig: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { theme } = useTheme()
  const isDark = theme === 'dark'

  return (
    <ConfigProvider
      locale={zhCN}
      theme={{
        token: {
          colorPrimary: '#667eea',
          borderRadius: 8,
          colorBgContainer: isDark ? '#1f1f1f' : '#ffffff',
          colorBgElevated: isDark ? '#262626' : '#ffffff',
          colorBgLayout: isDark ? '#141414' : '#f0f2f5',
          colorText: isDark ? 'rgba(255, 255, 255, 0.88)' : 'rgba(0, 0, 0, 0.88)',
          colorTextSecondary: isDark ? 'rgba(255, 255, 255, 0.65)' : 'rgba(0, 0, 0, 0.65)',
          colorBorder: isDark ? '#424242' : '#d9d9d9',
          colorBorderSecondary: isDark ? '#303030' : '#f0f0f0',
        },
        algorithm: isDark ? antdTheme.darkAlgorithm : antdTheme.defaultAlgorithm,
        components: {
          Menu: {
            darkItemBg: '#001529',
            darkItemSelectedBg: '#667eea',
            darkItemHoverBg: 'rgba(255, 255, 255, 0.08)',
          },
          Card: {
            colorBgContainer: isDark ? '#1f1f1f' : '#ffffff',
          },
          Table: {
            headerBg: isDark ? '#1f1f1f' : '#fafafa',
            rowHoverBg: isDark ? '#2a2a2a' : '#fafafa',
          },
          Input: {
            colorBgContainer: isDark ? '#1f1f1f' : '#ffffff',
          },
          Select: {
            colorBgContainer: isDark ? '#1f1f1f' : '#ffffff',
          },
          Modal: {
            contentBg: isDark ? '#1f1f1f' : '#ffffff',
            headerBg: isDark ? '#1f1f1f' : '#ffffff',
          },
          Drawer: {
            colorBgElevated: isDark ? '#1f1f1f' : '#ffffff',
          },
        },
      }}
    >
      <AntdApp>
        {children}
      </AntdApp>
    </ConfigProvider>
  )
}

const App: React.FC = () => {
  return (
    <ThemeProvider>
      <ThemeConfig>
        <RouterProvider router={router} />
      </ThemeConfig>
    </ThemeProvider>
  )
}

export default App