import { describe, it, expect, vi, beforeEach } from 'vitest'
import { workflowApi } from '@/services/workflowApi'
import * as api from '@/services/api'

vi.mock('@/services/api', () => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  del: vi.fn(),
}))

vi.mock('@/store/authStore', () => ({
  useAuthStore: {
    getState: () => ({ workspaceId: 'test-ws-id' }),
  },
}))

describe('workflowApi', () => {
  beforeEach(() => { vi.clearAllMocks() })

  describe('getWorkflows', () => {
    it('should call GET /workflows with params', async () => {
      vi.mocked(api.get).mockResolvedValue({ items: [], total: 0, page: 1, size: 10 })
      await workflowApi.getWorkflows({ page: 1, size: 10 })
      expect(api.get).toHaveBeenCalledWith('/workflows', { page: 1, size: 10, workspaceId: 'test-ws-id' })
    })
  })

  describe('getWorkflow', () => {
    it('should call GET /workflows/:id', async () => {
      vi.mocked(api.get).mockResolvedValue({ id: 'wf-1' })
      await workflowApi.getWorkflow('wf-1')
      expect(api.get).toHaveBeenCalledWith('/workflows/wf-1')
    })
  })

  describe('createWorkflow', () => {
    it('should call POST /workflows', async () => {
      vi.mocked(api.post).mockResolvedValue({ id: 'wf-new' })
      await workflowApi.createWorkflow({ name: 'New Workflow', description: 'Test' })
      expect(api.post).toHaveBeenCalledWith('/workflows', expect.objectContaining({ name: 'New Workflow' }))
    })
  })

  describe('updateWorkflow', () => {
    it('should call PUT /workflows/:id', async () => {
      vi.mocked(api.put).mockResolvedValue({ id: 'wf-1', name: 'Updated' })
      await workflowApi.updateWorkflow('wf-1', { name: 'Updated' })
      expect(api.put).toHaveBeenCalledWith('/workflows/wf-1', { name: 'Updated' })
    })
  })

  describe('deleteWorkflow', () => {
    it('should call DELETE /workflows/:id', async () => {
      vi.mocked(api.del).mockResolvedValue(undefined)
      await workflowApi.deleteWorkflow('wf-1')
      expect(api.del).toHaveBeenCalledWith('/workflows/wf-1')
    })
  })

  describe('publishWorkflow', () => {
    it('should call POST /workflows/:id/publish', async () => {
      vi.mocked(api.post).mockResolvedValue({ id: 'wf-1', status: 'published' })
      await workflowApi.publishWorkflow('wf-1')
      expect(api.post).toHaveBeenCalledWith('/workflows/wf-1/publish', {})
    })
  })

  describe('executeWorkflow', () => {
    it('should call POST /workflows/:id/execute', async () => {
      vi.mocked(api.post).mockResolvedValue({ id: 'exec-1' })
      await workflowApi.executeWorkflow('wf-1', { input: 'value' })
      expect(api.post).toHaveBeenCalledWith('/workflows/wf-1/execute', { input: 'value' })
    })
  })
})
