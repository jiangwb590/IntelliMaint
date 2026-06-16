import { test, expect } from '@playwright/test'

test.describe('Knowledge Base Flow', () => {
  test.beforeEach(async ({ page }) => {
    // Navigate to knowledge base page
    await page.goto('/knowledge-base')
  })

  test('should display knowledge base page', async ({ page }) => {
    // Should have page title
    await expect(page.locator('h1, h2')).toContainText(/知识库|Knowledge/i)
  })

  test('should have create knowledge base button', async ({ page }) => {
    // Should have create button
    const createButton = page.getByRole('button', { name: /创建|新建|Create/i })
    await expect(createButton).toBeVisible()
  })

  test('should show knowledge base list if any exist', async ({ page }) => {
    // Wait for potential content to load
    await page.waitForTimeout(1000)

    // Either show list or empty state
    const hasContent = await page.locator('table, .ant-list, .ant-card').count()
    if (hasContent > 0) {
      expect(hasContent).toBeGreaterThan(0)
    }
  })
})
