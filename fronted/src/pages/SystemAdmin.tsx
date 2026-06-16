import React, { useState, useEffect } from 'react'
import { Card, Table, Tag, Button, Avatar, Input, Select, Space, Modal, Form, Spin, message, Checkbox, Divider } from 'antd'
import {
  UserOutlined,
  PlusOutlined,
  EditOutlined,
  StopOutlined,
  CheckCircleOutlined,
  CloseCircleOutlined,
  SafetyCertificateOutlined,
  HistoryOutlined,
  SettingOutlined,
  ApartmentOutlined,
  DeleteOutlined,
} from '@ant-design/icons'
import styles from './SystemAdmin.module.css'
import api from '@/services/api'
import { useAuthStore } from '@/store/authStore'

/* ────────── 权限定义 ────────── */

const PERMISSION_GROUPS = [
  {
    group: '设备管理',
    permissions: [
      { key: 'equipment:view', label: '查看设备' },
      { key: 'equipment:edit', label: '编辑设备' },
      { key: 'equipment:delete', label: '删除设备' },
      { key: 'equipment:import', label: '导入设备' },
    ],
  },
  {
    group: '知识库',
    permissions: [
      { key: 'kb:view', label: '查看知识库' },
      { key: 'kb:edit', label: '编辑知识库' },
      { key: 'kb:delete', label: '删除知识库' },
      { key: 'kb:upload', label: '上传文档' },
    ],
  },
  {
    group: '运维管理',
    permissions: [
      { key: 'workorder:view', label: '查看工单' },
      { key: 'workorder:create', label: '创建工单' },
      { key: 'workorder:assign', label: '派单' },
      { key: 'inspection:view', label: '查看巡检' },
      { key: 'inspection:edit', label: '编辑巡检' },
    ],
  },
  {
    group: '报表与数据',
    permissions: [
      { key: 'report:view', label: '查看报表' },
      { key: 'report:export', label: '导出报表' },
      { key: 'dashboard:view', label: '查看大屏' },
    ],
  },
  {
    group: '系统管理',
    permissions: [
      { key: 'system:user', label: '用户管理' },
      { key: 'system:role', label: '角色管理' },
      { key: 'system:config', label: '系统配置' },
      { key: 'system:audit', label: '审计日志' },
    ],
  },
]

/* 角色默认权限映射 */
const DEFAULT_ROLE_PERMISSIONS: Record<string, string[]> = {
  owner: PERMISSION_GROUPS.flatMap(g => g.permissions.map(p => p.key)),
  admin: PERMISSION_GROUPS.flatMap(g => g.permissions.map(p => p.key)),
  engineer: ['equipment:view', 'equipment:edit', 'kb:view', 'kb:upload', 'workorder:view', 'workorder:create', 'inspection:view', 'inspection:edit', 'report:view', 'report:export', 'dashboard:view'],
  worker: ['equipment:view', 'kb:view', 'workorder:view', 'workorder:create', 'inspection:view', 'report:view', 'dashboard:view'],
  member: ['equipment:view', 'kb:view', 'workorder:view', 'inspection:view', 'report:view', 'dashboard:view'],
}

/* ────────── 组件 ────────── */

const SystemAdmin: React.FC = () => {
  const [activeTab, setActiveTab] = useState('users')
  const [addUserModalOpen, setAddUserModalOpen] = useState(false)
  const [editRoleModalOpen, setEditRoleModalOpen] = useState(false)
  const [editingUser, setEditingUser] = useState<any>(null)
  const [editingRoleName, setEditingRoleName] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [form] = Form.useForm()
  const [roleForm] = Form.useForm()

  // 新增角色弹窗
  const [addRoleModalOpen, setAddRoleModalOpen] = useState(false)
  const [addRoleForm] = Form.useForm()

  // 编辑权限弹窗
  const [permModalOpen, setPermModalOpen] = useState(false)
  const [permEditingRole, setPermEditingRole] = useState<string>('')
  const [permCheckedList, setPermCheckedList] = useState<string[]>([])

  const [users, setUsers] = useState<any[]>([])
  const [roles, setRoles] = useState<any[]>([])
  const [logs, setLogs] = useState<any[]>([])
  const [loading, setLoading] = useState(false)

  const workspaceId = useAuthStore(s => s.workspaceId)

  useEffect(() => {
    if (activeTab === 'users') loadUsers()
    else if (activeTab === 'roles') loadRoles()
    else if (activeTab === 'logs') loadLogs()
  }, [activeTab])

  const loadUsers = async () => {
    setLoading(true)
    try {
      const res = await api.get('/users')
      setUsers(Array.isArray(res) ? res : [])
    } catch {
      setUsers([])
      message.error('加载用户列表失败')
    } finally {
      setLoading(false)
    }
  }

  const loadRoles = async () => {
    setLoading(true)
    try {
      const res = await api.get('/users/roles')
      setRoles(Array.isArray(res) ? res : [])
    } catch {
      setRoles([])
      message.error('加载角色列表失败')
    } finally {
      setLoading(false)
    }
  }

  const loadLogs = async () => {
    setLoading(true)
    try {
      const res = await api.get('/audit-logs', { params: { page: 0, size: 20 } })
      const data = (res as any)?.content || res || []
      setLogs(Array.isArray(data) ? data : [])
    } catch {
      setLogs([])
      message.error('加载审计日志失败')
    } finally {
      setLoading(false)
    }
  }

  /* ── 添加用户（含角色设置） ── */
  const handleAddUser = async () => {
    try {
      const values = await form.validateFields()
      setSubmitting(true)
      const registerRes = await api.post('/auth/register', {
        username: values.username,
        email: values.email,
        password: values.password,
        confirmPassword: values.password,
      }) as any

      // 注册成功后，将用户添加到当前工作空间并设置角色
      const newUserId = registerRes?.user?.id || registerRes?.id
      if (newUserId && values.role) {
        try {
          await api.put(`/users/${newUserId}/role`, { role: values.role })
        } catch {
          // 角色设置失败不影响用户创建
          console.warn('设置用户角色失败，可后续手动编辑')
        }
      }

      message.success('用户创建成功')
      setAddUserModalOpen(false)
      form.resetFields()
      loadUsers()
    } catch (err: any) {
      if (err?.errorFields) return
      message.error(err?.message || '创建用户失败')
    } finally {
      setSubmitting(false)
    }
  }

  /* ── 编辑用户角色 ── */
  const handleEditRole = async () => {
    if (!editingUser) return
    try {
      const values = await roleForm.validateFields()
      setSubmitting(true)
      await api.put(`/users/${editingUser.id}/role`, { role: values.role })
      message.success('角色已更新')
      setEditRoleModalOpen(false)
      setEditingUser(null)
      roleForm.resetFields()
      loadUsers()
    } catch (err: any) {
      if (err?.errorFields) return
      message.error(err?.message || '更新角色失败')
    } finally {
      setSubmitting(false)
    }
  }

  /* ── 禁用/启用用户 ── */
  const handleToggleStatus = async (record: any) => {
    const newStatus = record.status === 'active' ? 'disabled' : 'active'
    const actionText = newStatus === 'disabled' ? '禁用' : '启用'
    Modal.confirm({
      title: `确认${actionText}用户`,
      content: `确定要${actionText}用户 "${record.username}" 吗？`,
      onOk: async () => {
        try {
          await api.put(`/users/${record.id}/status`, { status: newStatus })
          message.success(`用户已${actionText}`)
          loadUsers()
        } catch {
          message.error(`${actionText}用户失败`)
        }
      },
    })
  }

  /* ── 新增角色 ── */
  const handleAddRole = async () => {
    try {
      const values = await addRoleForm.validateFields()
      setSubmitting(true)
      await api.post('/users/roles', { name: values.name })
      message.success('角色创建成功')
      setAddRoleModalOpen(false)
      addRoleForm.resetFields()
      loadRoles()
    } catch (err: any) {
      if (err?.errorFields) return
      message.error(err?.response?.data?.message || err?.message || '创建角色失败')
    } finally {
      setSubmitting(false)
    }
  }

  /* ── 编辑权限 ── */
  const handleOpenPermEdit = (roleName: string) => {
    setPermEditingRole(roleName)
    // 加载该角色已有权限（优先从默认映射，否则空）
    setPermCheckedList(DEFAULT_ROLE_PERMISSIONS[roleName] || [])
    setPermModalOpen(true)
  }

  const handleSavePermissions = () => {
    // 将权限存储到 localStorage 作为临时方案
    // 后续可接入后端 API 持久化
    const storageKey = `role_permissions_${workspaceId}`
    const stored = JSON.parse(localStorage.getItem(storageKey) || '{}')
    stored[permEditingRole] = permCheckedList
    localStorage.setItem(storageKey, JSON.stringify(stored))
    message.success(`"${permEditingRole}" 权限已保存`)
    setPermModalOpen(false)
  }

  const handlePermChange = (checkedValues: string[]) => {
    setPermCheckedList(checkedValues)
  }

  const tabItems = [
    { key: 'users', label: '用户管理', icon: <UserOutlined /> },
    { key: 'roles', label: '角色权限', icon: <SafetyCertificateOutlined /> },
    { key: 'org', label: '组织架构', icon: <ApartmentOutlined /> },
    { key: 'logs', label: '操作日志', icon: <HistoryOutlined /> },
    { key: 'config', label: '系统配置', icon: <SettingOutlined /> },
  ]

  /* ── 角色显示映射 ── */
  const roleDisplayMap: Record<string, { text: string; color: string }> = {
    owner: { text: '管理员', color: 'purple' },
    admin: { text: '系统管理员', color: 'geekblue' },
    member: { text: '成员', color: 'blue' },
    engineer: { text: '工程师', color: 'orange' },
    worker: { text: '维修工', color: 'green' },
  }

  /* ── 角色图标映射 ── */
  const roleIconMap: Record<string, { icon: string; color: string }> = {
    owner: { icon: '👔', color: '#722ed1' },
    admin: { icon: '⚙️', color: '#595959' },
    member: { icon: '👤', color: '#1677ff' },
    engineer: { icon: '🔧', color: '#fa8c16' },
    worker: { icon: '🔩', color: '#52c41a' },
  }

  /* ── 用户表格列 ── */
  const userColumns = [
    { title: '用户ID', dataIndex: 'id', key: 'id', width: 100, render: (v: string) => <span style={{ fontFamily: 'monospace', fontSize: 12 }}>{v?.substring(0, 8)}...</span> },
    { title: '用户名', dataIndex: 'username', key: 'username', width: 120, render: (v: string) => <Space><Avatar size="small" icon={<UserOutlined />} />{v}</Space> },
    { title: '邮箱', dataIndex: 'email', key: 'email', width: 180 },
    { title: '角色', dataIndex: 'role', key: 'role', width: 120, render: (v: string) => {
      const display = roleDisplayMap[v] || { text: v || '成员', color: 'default' }
      return <Tag color={display.color}>{display.text}</Tag>
    }},
    { title: '状态', dataIndex: 'status', key: 'status', width: 80, render: (v: string) => v === 'active' ? <Tag color="green"><CheckCircleOutlined /> 活跃</Tag> : <Tag><CloseCircleOutlined /> {v || '未知'}</Tag> },
    { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 160, render: (v: string) => v ? new Date(v).toLocaleString('zh-CN') : '-' },
    { title: '操作', key: 'action', width: 160, render: (_: any, record: any) => (
      <Space size="small">
        <Button type="link" size="small" icon={<EditOutlined />} onClick={() => {
          setEditingUser(record)
          setEditingRoleName(record.role || 'member')
          setEditRoleModalOpen(true)
          roleForm.setFieldsValue({ role: record.role || 'member' })
        }}>编辑</Button>
        <Button type="link" size="small" danger={record.status === 'active'} icon={<StopOutlined />} onClick={() => handleToggleStatus(record)}>
          {record.status === 'active' ? '禁用' : '启用'}
        </Button>
      </Space>
    )},
  ]

  /* ── 日志列 ── */
  const logColumns = [
    { title: '时间', dataIndex: 'createdAt', key: 'time', width: 160, render: (v: string) => v ? new Date(v).toLocaleString('zh-CN') : '-' },
    { title: '用户', dataIndex: 'userName', key: 'user', width: 100 },
    { title: '操作', dataIndex: 'action', key: 'action', width: 120 },
    { title: '资源类型', dataIndex: 'resourceType', key: 'resourceType', width: 120 },
    { title: '详情', dataIndex: 'details', key: 'detail' },
    { title: '结果', dataIndex: 'result', key: 'result', width: 80, render: (v: string) => v === 'SUCCESS' ? <Tag color="green">成功</Tag> : v === 'FAILURE' ? <Tag color="red">失败</Tag> : <Tag>{v || '-'}</Tag> },
  ]

  /* ── 所有可选角色列表（用于下拉框） ── */
  const allRoleOptions = [
    { value: 'owner', label: '管理员' },
    { value: 'admin', label: '系统管理员' },
    { value: 'engineer', label: '工程师' },
    { value: 'worker', label: '维修工' },
    { value: 'member', label: '普通成员' },
    ...roles.filter(r => !roleDisplayMap[r.name]).map(r => ({ value: r.name, label: r.name })),
  ]

  return (
    <div className={styles.container}>
      <div className={styles.pageHeader}>
        <div>
          <div className={styles.pageTitle}>系统管理</div>
          <div className={styles.pageSub}>用户、角色、权限、审计一体化管理</div>
        </div>
      </div>

      <Card className={styles.mainCard}>
        {/* Tab */}
        <div className={styles.tabBar}>
          {tabItems.map(tab => (
            <div key={tab.key} className={`${styles.tab} ${activeTab === tab.key ? styles.tabActive : ''}`} onClick={() => setActiveTab(tab.key)}>
              {tab.icon} {tab.label}
            </div>
          ))}
        </div>

        {/* 用户管理 */}
        {activeTab === 'users' && (
          <div>
            <div className={styles.toolbar}>
              <div className={styles.toolbarLeft}>
                <Input.Search placeholder="搜索用户名/邮箱" style={{ width: 260 }} />
              </div>
              <Button type="primary" icon={<PlusOutlined />} onClick={() => setAddUserModalOpen(true)}>添加用户</Button>
            </div>
            <Spin spinning={loading}>
              <Table dataSource={users} columns={userColumns} rowKey="id" pagination={{ pageSize: 10, showTotal: (t) => `共 ${t} 名用户` }} size="middle" locale={{ emptyText: '暂无用户数据' }} />
            </Spin>
          </div>
        )}

        {/* 角色权限 */}
        {activeTab === 'roles' && (
          <Spin spinning={loading}>
            <div className={styles.roleToolbar}>
              <span style={{ color: '#8c8c8c', fontSize: 13 }}>角色定义了用户在系统中的权限范围</span>
              <Button type="primary" icon={<PlusOutlined />} onClick={() => setAddRoleModalOpen(true)}>新增角色</Button>
            </div>
            <div className={styles.roleGrid}>
              {roles.length === 0 ? (
                <div style={{ textAlign: 'center', padding: 60, color: '#8c8c8c' }}>暂无角色数据</div>
              ) : roles.map((role, i) => {
                const display = roleDisplayMap[role.name] || { text: role.name, color: 'default' }
                const iconInfo = roleIconMap[role.name] || { icon: '👤', color: '#8c8c8c' }
                return (
                  <div key={i} className={styles.roleCard} style={{ borderTop: `3px solid ${iconInfo.color}` }}>
                    <div className={styles.roleIcon}>{iconInfo.icon}</div>
                    <div className={styles.roleName}>{display.text}</div>
                    <div className={styles.rolePerms}>{role.name} {role.isSystem ? '(系统角色)' : '(自定义)'}</div>
                    <div className={styles.roleUsers}>{role.userCount ?? 0} 人</div>
                    <Space size="small">
                      <Button size="small" type="link" icon={<EditOutlined />} onClick={() => handleOpenPermEdit(role.name)}>编辑权限</Button>
                      {!role.isSystem && (
                        <Button size="small" type="link" danger icon={<DeleteOutlined />}>删除</Button>
                      )}
                    </Space>
                  </div>
                )
              })}
            </div>
          </Spin>
        )}

        {/* 组织架构 */}
        {activeTab === 'org' && (
          <div style={{ textAlign: 'center', padding: 60, color: '#8c8c8c' }}>
            <ApartmentOutlined style={{ fontSize: 40, marginBottom: 12 }} />
            <div>组织架构树形图（待实现）</div>
          </div>
        )}

        {/* 操作日志 */}
        {activeTab === 'logs' && (
          <Spin spinning={loading}>
            <Table dataSource={logs} columns={logColumns} rowKey="id" pagination={{ pageSize: 10 }} size="middle" locale={{ emptyText: '暂无审计日志' }} />
          </Spin>
        )}

        {/* 系统配置 */}
        {activeTab === 'config' && (
          <div style={{ textAlign: 'center', padding: 60, color: '#8c8c8c' }}>
            <SettingOutlined style={{ fontSize: 40, marginBottom: 12 }} />
            <div>系统配置（参数、通知、集成等）</div>
          </div>
        )}
      </Card>

      {/* 添加用户弹窗 */}
      <Modal
        title="添加用户"
        open={addUserModalOpen}
        onCancel={() => { setAddUserModalOpen(false); form.resetFields() }}
        onOk={handleAddUser}
        confirmLoading={submitting}
        okText="确认创建"
        width={480}
      >
        <Form form={form} layout="vertical">
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
            <Form.Item label="用户名" name="username" rules={[{ required: true, message: '请输入用户名' }]}><Input placeholder="用户名" /></Form.Item>
            <Form.Item label="邮箱" name="email" rules={[{ required: true, message: '请输入邮箱' }, { type: 'email', message: '邮箱格式不正确' }]}><Input placeholder="邮箱地址" /></Form.Item>
            <Form.Item label="角色" name="role" initialValue="member">
              <Select options={allRoleOptions} />
            </Form.Item>
            <Form.Item label="初始密码" name="password" rules={[{ required: true, message: '请输入密码' }, { min: 8, message: '密码至少8位' }]}><Input.Password placeholder="默认密码" /></Form.Item>
          </div>
        </Form>
      </Modal>

      {/* 编辑用户角色弹窗 */}
      <Modal
        title={`编辑用户角色 - ${editingUser?.username || ''}`}
        open={editRoleModalOpen}
        onCancel={() => { setEditRoleModalOpen(false); setEditingUser(null); roleForm.resetFields() }}
        onOk={handleEditRole}
        confirmLoading={submitting}
        okText="保存"
        width={400}
      >
        <Form form={roleForm} layout="vertical">
          <Form.Item label="角色" name="role" rules={[{ required: true, message: '请选择角色' }]}>
            <Select options={allRoleOptions} />
          </Form.Item>
        </Form>
        <div style={{ color: '#8c8c8c', fontSize: 12, marginTop: -8 }}>
          当前角色：{roleDisplayMap[editingRoleName]?.text || editingRoleName || '未设置'}
        </div>
      </Modal>

      {/* 新增角色弹窗 */}
      <Modal
        title="新增角色"
        open={addRoleModalOpen}
        onCancel={() => { setAddRoleModalOpen(false); addRoleForm.resetFields() }}
        onOk={handleAddRole}
        confirmLoading={submitting}
        okText="创建"
        width={420}
      >
        <Form form={addRoleForm} layout="vertical">
          <Form.Item label="角色标识" name="name" rules={[
            { required: true, message: '请输入角色标识' },
            { min: 2, message: '至少2个字符' },
            { pattern: /^[a-zA-Z0-9_]+$/, message: '仅支持字母、数字、下划线' },
          ]} extra="角色标识用于系统内部引用，如 supervisor、inspector 等">
            <Input placeholder="如 supervisor" />
          </Form.Item>
        </Form>
        <div style={{ color: '#8c8c8c', fontSize: 12 }}>
          创建后可在"编辑权限"中配置该角色的具体权限
        </div>
      </Modal>

      {/* 编辑权限弹窗 */}
      <Modal
        title={`编辑权限 - ${roleDisplayMap[permEditingRole]?.text || permEditingRole}`}
        open={permModalOpen}
        onCancel={() => setPermModalOpen(false)}
        onOk={handleSavePermissions}
        okText="保存权限"
        width={560}
      >
        <Checkbox.Group
          value={permCheckedList}
          onChange={(vals) => handlePermChange(vals as string[])}
          style={{ width: '100%' }}
        >
          {PERMISSION_GROUPS.map(group => (
            <div key={group.group} style={{ marginBottom: 16 }}>
              <Divider orientation="left" style={{ margin: '0 0 8px 0', fontSize: 13 }}>{group.group}</Divider>
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px 16px' }}>
                {group.permissions.map(perm => (
                  <Checkbox key={perm.key} value={perm.key}>{perm.label}</Checkbox>
                ))}
              </div>
            </div>
          ))}
        </Checkbox.Group>
      </Modal>
    </div>
  )
}

export default SystemAdmin
