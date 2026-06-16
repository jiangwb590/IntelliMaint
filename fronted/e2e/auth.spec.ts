import { test, expect } from '@playwright/test'

test.describe('Authentication Flow', () => {
  test('should display login page', async ({ page }) => {
    await page.goto('/')

    // Should redirect to login if not authenticated
    await expect(page).toHaveURL(/.*login/)

    // Login page should have key elements
    await expect(page.locator('h1')).toBeVisible()
  })

  test('should show login form elements', async ({ page }) => {
    await page.goto('/login')

    // Should have username input
    await expect(page.getByPlaceholder(/用户名|username/i)).toBeVisible()

    // Should have password input
    await expect(page.getByPlaceholder(/密码|password/i)).toBeVisible()

    // Should have login button
    await expect(page.getByRole('button', { name: /登录/i })).toBeVisible()
  })

  test('should show GitHub OAuth button', async ({ page }) => {
    await page.goto('/login')

    // Should have GitHub login button
    const githubButton = page.locator('button:has-text("GitHub")')
    await expect(githubButton).toBeVisible()
  })
})
