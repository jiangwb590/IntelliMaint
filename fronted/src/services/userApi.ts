import { get, put } from './api'
import type { User } from '@/types'

export const userApi = {
  // 获取用户信息
  getProfile: () =>
    get<User>('/users/profile'),

  // 更新用户信息
  updateProfile: (data: Partial<User>) =>
    put<User>('/users/profile', data),

  // 上传头像
  uploadAvatar: (file: File) => {
    const formData = new FormData()
    formData.append('avatar', file)
    return put<{ avatarUrl: string }>('/users/avatar', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    })
  },

  // 修改密码
  changePassword: (data: {
    currentPassword: string
    newPassword: string
  }) =>
    put<void>('/users/password', data),
}
