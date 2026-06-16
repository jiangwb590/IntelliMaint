import React, { useEffect } from 'react'
import { Spin, message } from 'antd'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { useAuthStore } from '@/store/authStore'
import { authApi } from '@/services/authApi'
import styles from './OAuthCallback.module.css'

/**
 * OAuth 回调页面
 * 处理 GitHub 等第三方登录回调
 */
/**
 * 解析JWT token获取用户信息
 */
const parseJwt = (token: string) => {
  try {
    const base64Url = token.split('.')[1]
    const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/')
    const jsonPayload = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    )
    return JSON.parse(jsonPayload)
  } catch (e) {
    console.error('Failed to parse JWT:', e)
    return null
  }
}

const OAuthCallback: React.FC = () => {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const { setAuth } = useAuthStore()

  useEffect(() => {
    const handleCallback = async () => {
      const code = searchParams.get('code')
      const token = searchParams.get('token')
      const tokenType = searchParams.get('tokenType')
      const error = searchParams.get('error')

      if (error) {
        message.error('授权失败: ' + error)
        navigate('/login')
        return
      }

      // 后端直接返回 token 的情况（后端处理OAuth流程）
      if (token) {
        try {
          // 从JWT token中解析用户信息
          const jwtPayload = parseJwt(token)
          console.log('JWT Payload:', jwtPayload)

          if (!jwtPayload) {
            throw new Error('无法解析JWT token')
          }

          // JWT中的字段：sub是username，userId是用户ID
          const user = {
            id: jwtPayload.userId || jwtPayload.sub,
            username: jwtPayload.sub,
            email: jwtPayload.email || '',
            avatarUrl: jwtPayload.avatarUrl || '',
          }

          console.log('Parsed user:', user)
          setAuth(token, user)
          message.success('GitHub 登录成功！')
          navigate('/home')
        } catch (error: any) {
          console.error('OAuth callback error:', error)
          message.error('登录处理失败: ' + (error?.message || '请重试'))
          navigate('/login')
        }
        return
      }

      // 前端处理OAuth流程的情况（使用 code 换取 token）
      if (!code) {
        message.error('授权码获取失败')
        navigate('/login')
        return
      }

      try {
        // 使用 code 完成登录
        const result: any = await authApi.githubLoginWithCode(code)

        if (result.code === 200 && result.data) {
          const { token, user } = result.data

          // 保存认证信息
          setAuth(token, user)

          message.success('GitHub 登录成功！')
          navigate('/home')
        } else {
          message.error(result.message || '登录失败')
          navigate('/login')
        }
      } catch (error: any) {
        console.error('OAuth callback error:', error)
        message.error('登录处理失败，请重试')
        navigate('/login')
      }
    }

    handleCallback()
  }, [searchParams, navigate, setAuth])

  return (
    <div className={styles.container}>
      <Spin size="large" tip="正在处理登录..." />
    </div>
  )
}

export default OAuthCallback
