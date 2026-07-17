const { test, expect } = require('@playwright/test')
const {
  fulfillJson,
  installApiMocks,
  installSession,
  jpegFixture,
  observePage,
  pngFixture
} = require('./support')

test('商家身份证明上传保留 PNG 和 JPEG 文件名且不再出现固定收款码', async ({ page }) => {
  const assertClean = observePage(page)
  await installSession(page, {
    id: 201,
    username: 'browser-seller',
    nickname: '浏览器商家',
    role: 'SELLER',
    kycStatus: 'UNSUBMITTED',
    kycFiles: ''
  })
  const uploadedBodies = []
  let nextAssetId = 70
  await installApiMocks(page, {
    'POST /api/upload/kyc': async (route, request) => {
      uploadedBodies.push(request.postDataBuffer().toString('latin1'))
      await fulfillJson(route, { assetId: nextAssetId++ })
    }
  })

  await page.goto('/profile')
  await expect(page.getByText('商家资料审核')).toBeVisible()
  await expect(page.getByText('未提交')).toBeVisible()
  await expect(page.getByText('收款二维码')).toHaveCount(0)
  const input = page.locator('.kyc-card input[type=file]')
  await input.setInputFiles({ name: 'identity.png', mimeType: 'image/png', buffer: pngFixture })
  await expect.poll(() => uploadedBodies.length).toBe(1)
  await input.setInputFiles({ name: 'identity.jpeg', mimeType: 'image/jpeg', buffer: jpegFixture })
  await expect.poll(() => uploadedBodies.length).toBe(2)
  expect(uploadedBodies[0]).toContain('filename="identity.png"')
  expect(uploadedBodies[1]).toContain('filename="identity.jpeg"')
  await expect(page.locator('.payment-preview')).toBeVisible()
  assertClean()
})

test('private asset denial statuses remain observable to the browser', async ({ page }) => {
  await installApiMocks(page, {
    'GET /api/private-file/401': route => fulfillJson(route, null, 401),
    'GET /api/private-file/403': route => fulfillJson(route, null, 403)
  })
  await page.goto('/login')
  const statuses = await page.evaluate(async () => Promise.all([
    fetch('/api/private-file/401').then(response => response.status),
    fetch('/api/private-file/403').then(response => response.status)
  ]))
  expect(statuses).toEqual([401, 403])
})
