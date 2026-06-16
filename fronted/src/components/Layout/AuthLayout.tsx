import React from 'react'
import { Outlet } from 'react-router-dom'
import styles from './AuthLayout.module.css'

interface AuthLayoutProps {
  children: React.ReactNode
}

const AuthLayout: React.FC<AuthLayoutProps> = ({ children }) => {
  return (
    <div className={styles.container}>
      {children}
    </div>
  )
}

export default AuthLayout