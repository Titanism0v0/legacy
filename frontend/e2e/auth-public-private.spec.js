const { test, expect } = require('@playwright/test')
const { fulfillJson, installApiMocks, installSession, observePage } = require('./support')

test('anonymous public access, login, and protected-route redirect remain compatible', async ({ page }) => {
  const assertClean = observePage(page)
  const productHeaders = []
  await installApiMocks(page, {
    'GET /api/product/list': async (route, request) => {
      productHeaders.push(request.headers())
      await fulfillJson(route, { current: 1, size: 10, total: 0, records: [] })
    },
    'POST /api/user/login': async route => {
      await fulfillJson(route, {
        token: 'e2e-login-token',
        user: { id: 101, username: 'browser-user', nickname: '浏览器测试用户', role: 'USER' }
      })
    }
  })

  await page.goto('/home')
  await expect(page).toHaveURL(/\/home$/)
  await expect.poll(() => productHeaders.length).toBeGreaterThan(0)
  expect(productHeaders[0].authorization).toBeUndefined()

  await page.goto('/profile')
  await expect(page).toHaveURL(/\/login$/)
  await page.getByPlaceholder('请输入用户名').fill('browser-user')
  await page.getByPlaceholder('请输入密码').fill('test-only-password')
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(page).toHaveURL(/\/home$/)
  await expect.poll(() => productHeaders.some(headers => headers.authorization === 'Bearer e2e-login-token')).toBe(true)
  assertClean()
})

test('authenticated chat uses the expected websocket path without putting token in logs', async ({ page }) => {
  const assertClean = observePage(page)
  await installSession(page, { id: 101, username: 'browser-user', role: 'USER' })
  await installApiMocks(page)

  await page.goto('/chat')
  await expect(page.getByRole('heading', { name: '私信会话' })).toBeVisible()
  await expect.poll(async () => {
    const urls = await page.evaluate(() => window.__e2eWebSocketUrls)
    return urls.find(url => url.includes('/api/ws/chat')) || ''
  }).not.toBe('')
  const urls = await page.evaluate(() => window.__e2eWebSocketUrls)
  const chatUrl = urls.find(url => url.includes('/api/ws/chat'))
  expect(chatUrl).toMatch(/^ws:\/\/127\.0\.0\.1:4173\/api\/ws\/chat\?token=/)
  assertClean()
})
