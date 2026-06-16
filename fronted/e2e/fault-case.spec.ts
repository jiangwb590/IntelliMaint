import { test, expect } from '@playwright/test'

test.describe('Fault Case Flow', () => {
  test('should display fault case list page', async ({ page }) => {
    await page.goto('/fault-cases')

    // Should have page title
    await expect(page.locator('h1, h2')).toContainText(/故障案例|Fault Case/i)
  })

  test('should have create fault case button', async ({ page }) => {
    await page.goto('/fault-cases')

    // Should have create button
    const createButton = page.getByRole('button', { name: /创建|新建|Create/i })
    await expect(createButton).toBeVisible()
  })

  test('should navigate to fault command center', async ({ page }) => {
    await page.goto('/fault-command-center')

    // Should load the page
    await expect(page.locator('h1, h2')).toContainText(/指挥台|Command Center/i)
  })

  test('should navigate to equipment list', async ({ page }) => {
    await page.goto('/equipment')

    // Should have equipment page title
    await expect(page.locator('h1, h2')).toContainText(/设备|Equipment/i)
  })
})
