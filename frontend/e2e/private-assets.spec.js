const { test, expect } = require('@playwright/test')
const {
  fulfillJson,
  installApiMocks,
  installSession,
  jpegFixture,
  observePage,
  pngFixture
} = require('./support')

test('private QR blob survives refresh and PNG/JPEG upload names are preserved', async ({ page }) => {
  const assertClean = observePage(page)
  await installSession(page, { id: 101, username: 'browser-user', role: 'USER' })
  const privateReads = []
  const uploadedBodies = []
  let nextAssetId = 70
  await installApiMocks(page, {
    'POST /api/payment/prepay/7': async route => {
      await fulfillJson(route, {
        orderNo: 'E2E-ORDER-7', amount: 88, currency: 'CNY', receiverName: '测试收款方',
        sellerPaymentQrAssetId: 41, requiresPaymentProof: true, status: 'PAYMENT_PROCESSING'
      })
    },
    'GET /api/private-file/41': async (route, request) => {
      privateReads.push(request.headers())
      await route.fulfill({ status: 200, contentType: 'image/png', body: pngFixture })
    },
    'POST /api/upload/payment-proof': async (route, request) => {
      uploadedBodies.push(request.postDataBuffer().toString('latin1'))
      await fulfillJson(route, { assetId: nextAssetId++ })
    }
  })

  await page.goto('/payment?orderId=7&orderNo=E2E-ORDER-7&amount=88')
  await expect(page.locator('.qrcode-image')).toBeVisible()
  await page.reload()
  await expect(page.locator('.qrcode-image')).toBeVisible()
  await expect.poll(() => privateReads.length).toBeGreaterThanOrEqual(2)
  expect(privateReads.every(headers => headers.authorization === 'Bearer e2e-browser-token')).toBe(true)

  const input = page.locator('input[type=file]')
  await input.setInputFiles({ name: 'proof.png', mimeType: 'image/png', buffer: pngFixture })
  await expect.poll(() => uploadedBodies.length).toBe(1)
  await input.setInputFiles({ name: 'proof.jpeg', mimeType: 'image/jpeg', buffer: jpegFixture })
  await expect.poll(() => uploadedBodies.length).toBe(2)
  expect(uploadedBodies[0]).toContain('filename="proof.png"')
  expect(uploadedBodies[1]).toContain('filename="proof.jpeg"')
  await expect(page.locator('.proof-preview')).toBeVisible()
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
