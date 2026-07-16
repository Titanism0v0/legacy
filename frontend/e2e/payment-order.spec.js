const { test, expect } = require('@playwright/test')
const {
  fulfillJson,
  installApiMocks,
  installSession,
  observePage,
  pngFixture
} = require('./support')

test('buyer submits a payment proof asset ID to the order endpoint', async ({ page }) => {
  const assertClean = observePage(page)
  await installSession(page, { id: 101, username: 'browser-user', role: 'USER' })
  let confirmPayload
  await installApiMocks(page, {
    'POST /api/payment/prepay/7': route => fulfillJson(route, {
      orderNo: 'E2E-ORDER-7', amount: 88, currency: 'CNY', requiresPaymentProof: true
    }),
    'POST /api/upload/payment-proof': route => fulfillJson(route, { assetId: 72 }),
    'POST /api/order/confirm-payment/7': async (route, request) => {
      confirmPayload = request.postDataJSON()
      await fulfillJson(route, { status: 'PENDING_AUDIT' })
    }
  })

  await page.goto('/payment?orderId=7&orderNo=E2E-ORDER-7&amount=88')
  await page.locator('input[type=file]').setInputFiles({
    name: 'buyer-proof.png', mimeType: 'image/png', buffer: pngFixture
  })
  await page.getByRole('button', { name: 'Submit Proof' }).click()
  await expect(page).toHaveURL(/\/orders$/)
  expect(confirmPayload).toEqual({ paymentProofAssetId: 72 })
  assertClean()
})

test('administrator can open a payment proof as a blob preview', async ({ page }) => {
  const assertClean = observePage(page)
  await installSession(page, { id: 1, username: 'browser-admin', role: 'ADMIN' }, 'e2e-admin-token')
  await installApiMocks(page, {
    'GET /api/order/list': route => fulfillJson(route, [{
      id: 7,
      orderNo: 'E2E-ORDER-7',
      productTitle: '固定测试商品',
      buyerNickname: '测试买家',
      sellerNickname: '测试商家',
      quantity: 1,
      totalPrice: 88,
      status: 'PENDING_AUDIT',
      paymentProof: '72'
    }]),
    'GET /api/private-file/72': (route, request) => {
      expect(request.headers().authorization).toBe('Bearer e2e-admin-token')
      return route.fulfill({ status: 200, contentType: 'image/png', body: pngFixture })
    }
  })

  await page.goto('/admin/orders')
  await expect(page.getByText('E2E-ORDER-7').first()).toBeVisible()
  await page.getByRole('button', { name: '详情' }).first().click()
  await page.getByRole('button', { name: '查看付款凭证' }).click()
  await expect(page.locator('.payment-proof-preview')).toBeVisible()
  assertClean()
})
