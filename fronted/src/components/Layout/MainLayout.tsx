import React, { useState } from 'react'
import { Outlet, Link, useLocation, useNavigate } from 'react-router-dom'
import { Layout, Menu, Avatar, Dropdown, Button } from 'antd'
import {
  UserOutlined,
  HomeOutlined,
  DatabaseOutlined,
  ToolOutlined,
  ScheduleOutlined,
  HeartOutlined,
  BookOutlined,
  BarChartOutlined,
  SettingOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  FullscreenOutlined,
  ApiOutlined,
  BulbOutlined,
} from '@ant-design/icons'
import { useAuthStore } from '@/store/authStore'
import { useTheme } from '@/contexts/ThemeContext'
import NotificationCenter from '@/components/NotificationCenter'
import styles from './MainLayout.module.css'

const { Header, Sider, Content } = Layout

const MainLayout: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [collapsed, setCollapsed] = useState(false)
  const { logout, user } = useAuthStore()
  const { theme, toggleTheme } = useTheme()
  const location = useLocation()
  const navigate = useNavigate()

  const menuItems = [
    // 主导航
    { type: 'group' as const, label: '主导航' },
    { key: '/home', icon: <HomeOutlined />, label: <Link to="/home">首页工作台</Link> },
    { key: '/big-screen', icon: <FullscreenOutlined />, label: <Link to="/big-screen">数据大屏</Link> },

    // 设备管理
    { type: 'group' as const, label: '设备管理' },
    { key: '/equipment', icon: <DatabaseOutlined />, label: <Link to="/equipment">设备台账</Link> },
    { key: '/predictive-maintenance', icon: <HeartOutlined />, label: <Link to="/predictive-maintenance">AI预测性维护</Link> },
    { key: '/threshold-config', icon: <SettingOutlined />, label: <Link to="/threshold-config">阈值配置</Link> },

    // 维保管理
    { type: 'group' as const, label: '维保管理' },
    { key: '/inspection-plan', icon: <ScheduleOutlined />, label: <Link to="/inspection-plan">巡检计划</Link> },
    { key: '/work-order', icon: <ToolOutlined />, label: <Link to="/work-order">工单管理</Link> },

    // 知识报表
    { type: 'group' as const, label: '知识报表' },
    { key: '/knowledge-base', icon: <BookOutlined />, label: <Link to="/knowledge-base">知识库</Link> },
    { key: '/reports', icon: <BarChartOutlined />, label: <Link to="/reports">报表中心</Link> },

    // 数据接入
    { type: 'group' as const, label: '数据接入' },
    { key: '/adapter-manage', icon: <ApiOutlined />, label: <Link to="/adapter-manage">数据接入</Link> },

    // 系统
    { type: 'group' as const, label: '系统' },
    { key: '/settings', icon: <BulbOutlined />, label: <Link to="/settings">模型配置</Link> },
    { key: '/system-admin', icon: <SettingOutlined />, label: <Link to="/system-admin">系统管理</Link> },
  ]

  const selectedKey = (() => {
    const path = location.pathname
    if (path.startsWith('/equipment')) return '/equipment'
    if (path.startsWith('/predictive-maintenance')) return '/predictive-maintenance'
    if (path.startsWith('/threshold-config')) return '/threshold-config'
    if (path.startsWith('/inspection')) return '/inspection-plan'
    if (path.startsWith('/work-order')) return '/work-order'
    if (path.startsWith('/knowledge')) return '/knowledge-base'
    if (path.startsWith('/reports')) return '/reports'
    if (path.startsWith('/adapter-manage')) return '/adapter-manage'
    if (path.startsWith('/settings')) return '/settings'
    if (path.startsWith('/system-admin')) return '/system-admin'
    if (path.startsWith('/big-screen')) return '/big-screen'
    return '/home'
  })()

  const userMenuItems = [
    { key: 'profile', icon: <UserOutlined />, label: '个人资料', onClick: () => navigate('/system-admin') },
    { key: 'settings', icon: <SettingOutlined />, label: '账号设置', onClick: () => navigate('/system-admin') },
    { type: 'divider' as const },
    { key: 'logout', icon: <LogoutOutlined />, label: '退出登录', onClick: logout },
  ]

  return (
    <Layout className={styles.layout}>
      <Sider trigger={null} collapsible collapsed={collapsed} className={styles.sider} width={220}>
        <div className={styles.logo}>
          <div className={styles.logoIcon}>
            <DatabaseOutlined style={{ fontSize: 20, color: '#fff' }} />
          </div>
          {!collapsed && <span className={styles.logoText}>AI设备管理系统</span>}
        </div>
        <Menu mode="inline" selectedKeys={[selectedKey]} items={menuItems} className={styles.menu} theme="dark" />
      </Sider>
      <Layout>
        <Header className={styles.header}>
          <div className={styles.headerLeft}>
            <Button type="text" icon={collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />} onClick={() => setCollapsed(!collapsed)} className={styles.collapseBtn} />
          </div>
          <div className={styles.headerRight}>
            <Button type="text" icon={<BulbOutlined />} onClick={toggleTheme} title={theme === 'dark' ? '切换到浅色模式' : '切换到深色模式'} className={styles.themeBtn} />
            <NotificationCenter />
            <Dropdown menu={{ items: userMenuItems }} placement="bottomRight">
              <div className={styles.userInfo}>
                <Avatar size="small" icon={<UserOutlined />} className={styles.avatar} />
                {!collapsed && <span className={styles.username}>{user?.username || '用户'}</span>}
              </div>
            </Dropdown>
          </div>
        </Header>
        <Content className={styles.content}>{children}</Content>
      </Layout>
    </Layout>
  )
}

export default MainLayout
