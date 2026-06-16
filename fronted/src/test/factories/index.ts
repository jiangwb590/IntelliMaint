/**
 * 测试数据工厂
 *
 * 用法：
 *   import { createMockUser, createMockFaultCase } from '@/test/factories'
 *
 *   const user = createMockUser({ name: 'Custom Name' })
 */

import type { User, App } from '@/types'

// ==================== User ====================

export function createMockUser(overrides: Partial<User> = {}): User {
  return {
    id: 'user-' + Math.random().toString(36).slice(2, 9),
    username: 'user_' + Math.random().toString(36).slice(2, 6),
    name: 'Test User',
    email: 'test@example.com',
    createdAt: '2024-01-01T00:00:00Z',
    ...overrides,
  }
}

// ==================== App ====================

export function createMockApp(overrides: Partial<App> = {}): App {
  return {
    id: 'app-' + Math.random().toString(36).slice(2, 9),
    name: 'Test App',
    description: 'A test application',
    mode: 'chat',
    status: 'draft',
    createdBy: 'user-default',
    createdAt: '2024-01-01T00:00:00Z',
    updatedAt: '2024-01-01T00:00:00Z',
    ...overrides,
  }
}

// ==================== Equipment ====================

export interface MockEquipment {
  id: string
  name: string
  type: string
  status: 'running' | 'stopped' | 'maintenance' | 'fault'
  location: string
  healthScore: number
  createdAt: string
}

export function createMockEquipment(overrides: Partial<MockEquipment> = {}): MockEquipment {
  return {
    id: 'equip-' + Math.random().toString(36).slice(2, 9),
    name: 'Test Equipment',
    type: 'CNC Machine',
    status: 'running',
    location: 'Workshop A',
    healthScore: 85,
    createdAt: '2024-01-01T00:00:00Z',
    ...overrides,
  }
}

// ==================== Fault Case ====================

export interface MockFaultCase {
  id: string
  title: string
  equipmentId: string
  equipmentName: string
  status: 'pending' | 'processing' | 'pending_verify' | 'closed'
  severity: 'low' | 'medium' | 'high' | 'critical'
  createdAt: string
  updatedAt: string
}

export function createMockFaultCase(overrides: Partial<MockFaultCase> = {}): MockFaultCase {
  return {
    id: 'fault-' + Math.random().toString(36).slice(2, 9),
    title: 'Test Fault Case',
    equipmentId: 'equip-' + Math.random().toString(36).slice(2, 9),
    equipmentName: 'Test Equipment',
    status: 'pending',
    severity: 'medium',
    createdAt: '2024-01-01T00:00:00Z',
    updatedAt: '2024-01-01T00:00:00Z',
    ...overrides,
  }
}

// ==================== Knowledge Base ====================

export interface MockKnowledgeBase {
  id: string
  name: string
  description: string
  documentCount: number
  createdAt: string
}

export function createMockKnowledgeBase(overrides: Partial<MockKnowledgeBase> = {}): MockKnowledgeBase {
  return {
    id: 'kb-' + Math.random().toString(36).slice(2, 9),
    name: 'Test Knowledge Base',
    description: 'A test knowledge base',
    documentCount: 0,
    createdAt: '2024-01-01T00:00:00Z',
    ...overrides,
  }
}

// ==================== Workflow ====================

export interface MockWorkflow {
  id: string
  name: string
  description: string
  status: 'draft' | 'published' | 'archived'
  createdAt: string
  updatedAt: string
}

export function createMockWorkflow(overrides: Partial<MockWorkflow> = {}): MockWorkflow {
  return {
    id: 'wf-' + Math.random().toString(36).slice(2, 9),
    name: 'Test Workflow',
    description: 'A test workflow',
    status: 'draft',
    createdAt: '2024-01-01T00:00:00Z',
    updatedAt: '2024-01-01T00:00:00Z',
    ...overrides,
  }
}

// ==================== Conversation ====================

export interface MockConversation {
  id: string
  appId: string
  title: string
  messageCount: number
  createdAt: string
}

export function createMockConversation(overrides: Partial<MockConversation> = {}): MockConversation {
  return {
    id: 'conv-' + Math.random().toString(36).slice(2, 9),
    appId: 'app-' + Math.random().toString(36).slice(2, 9),
    title: 'Test Conversation',
    messageCount: 0,
    createdAt: '2024-01-01T00:00:00Z',
    ...overrides,
  }
}

// ==================== Alert ====================

export interface MockAlert {
  id: string
  title: string
  level: 'info' | 'warning' | 'error'
  source: string
  createdAt: string
  read: boolean
}

export function createMockAlert(overrides: Partial<MockAlert> = {}): MockAlert {
  return {
    id: 'alert-' + Math.random().toString(36).slice(2, 9),
    title: 'Test Alert',
    level: 'warning',
    source: 'Equipment',
    createdAt: '2024-01-01T00:00:00Z',
    read: false,
    ...overrides,
  }
}
