import React, { useEffect } from 'react'
import { Form, Input, Button, Checkbox, Typography, message } from 'antd'
import {
  UserOutlined,
  LockOutlined,
  DatabaseOutlined,
  BarChartOutlined,
  SyncOutlined,
  RocketOutlined,
  ToolOutlined,
} from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import { useAuthStore } from '@/store/authStore'
import styles from './Login.module.css'

const { Text } = Typography

interface LoginFormValues {
  username: string
  password: string
  remember: boolean
}

const featureList = [
  { icon: <RocketOutlined />, text: '大模型 + RAG + 知识图谱，智能故障诊断与推理' },
  { icon: <BarChartOutlined />, text: '预测性维护引擎，提前预警隐性故障风险' },
  { icon: <SyncOutlined />, text: '设备全生命周期业务闭环，数据自动沉淀复用' },
  { icon: <ToolOutlined />, text: '实时OEE/MTTR/MTBF监控，数字化决策支撑' },
]

const metrics = [
  { value: '↑32%', label: 'OEE提升' },
  { value: '↓68%', label: '非计划停机' },
  { value: '↓45%', label: 'MTTR缩短' },
]

const Login: React.FC = () => {
  const navigate = useNavigate()
  const { login, isLoading, isAuthenticated } = useAuthStore()
  const [loginForm] = Form.useForm()

  // 如果已登录，重定向到首页
  useEffect(() => {
    if (isAuthenticated) {
      navigate('/home')
    }
  }, [isAuthenticated, navigate])

  // 登录处理
  const handleLogin = async (values: LoginFormValues) => {
    try {
      await login(values.username, values.password)
      message.success('登录成功！')
      navigate('/home')
    } catch (error) {
      console.error('Login error:', error)
      message.error('登录失败，请检查用户名和密码')
    }
  }

  return (
    <div className={styles.container}>
      {/* 左侧宣传区域 */}
      <div className={styles.heroSection}>
        <div className={styles.bgCircles} />
        <div className={styles.bgGrid} />
        <div className={styles.heroContent}>
          <div className={styles.systemIcon}>
            <DatabaseOutlined />
          </div>
          <div className={styles.systemTitle}>
            智维通
          </div>
          <div className={styles.systemSubTitle}>
            AI大模型赋能 智能化设备管理系统
          </div>
          <div className={styles.systemSubtitle}>
            以AI认知赋能替代人工经验<br />构建设备全生命周期智能管理闭环
          </div>

          <div className={styles.featureList}>
            {featureList.map((item, i) => (
              <div key={i} className={styles.featureItem}>
                <div className={styles.featureIcon}>{item.icon}</div>
                <span>{item.text}</span>
              </div>
            ))}
          </div>

          <div className={styles.metricsRow}>
            {metrics.map((m, i) => (
              <div key={i} className={styles.metricItem}>
                <div className={styles.metricValue}>{m.value}</div>
                <div className={styles.metricLabel}>{m.label}</div>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* 右侧登录区域 */}
      <div className={styles.formSection}>
        <div className={styles.loginPanel}>
          <div className={styles.loginHeader}>
            <div className={styles.loginWelcome}>欢迎登录</div>
            <div className={styles.loginHint}>请使用您的企业账号登录系统</div>
          </div>

          <Form
            form={loginForm}
            name="login"
            layout="vertical"
            initialValues={{ remember: true }}
            onFinish={handleLogin}
            size="large"
            disabled={isLoading}
          >
            <Form.Item
              name="username"
              rules={[{ required: true, message: '请输入用户名或工号' }]}
            >
              <Input
                prefix={<UserOutlined className={styles.inputIcon} />}
                placeholder="请输入用户名或工号"
                autoComplete="username"
                className={styles.input}
              />
            </Form.Item>

            <Form.Item
              name="password"
              rules={[{ required: true, message: '请输入密码' }]}
            >
              <Input.Password
                prefix={<LockOutlined className={styles.inputIcon} />}
                placeholder="请输入密码"
                autoComplete="current-password"
                className={styles.input}
              />
            </Form.Item>

            <div className={styles.formOptions}>
              <Form.Item name="remember" valuePropName="checked" noStyle>
                <Checkbox className={styles.remember}>记住登录状态</Checkbox>
              </Form.Item>
              <span
                className={styles.forgotLink}
                onClick={() => message.info('请联系系统管理员重置密码')}
              >
                忘记密码？
              </span>
            </div>

            <Form.Item>
              <Button
                type="primary"
                htmlType="submit"
                block
                loading={isLoading}
                className={styles.submitBtn}
              >
                登 录
              </Button>
            </Form.Item>
          </Form>

          <div className={styles.loginFooter}>
            <Text className={styles.footerText}>智维通 AppBuilder</Text>
          </div>
        </div>
      </div>
    </div>
  )
}

export default Login
