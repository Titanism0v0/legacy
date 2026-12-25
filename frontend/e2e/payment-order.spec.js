const { test, expect } = require('@playwright/test')
const {
  fulfillJson,
  installApiMocks,
  installSession,
  observePage,
  pngFixture
} = require('./support')

test('买家使用动态二维码并查看中文支付状态', async ({ page }) => {
  const assertClean = observePage(page)
  await installSession(page, { id: 101, username: 'browser-user', role: 'USER' })
  let statusRequests = 0
  const qrCodeImage = `data:image/png;base64,${pngFixture.toString('base64')}`
  await installApiMocks(page, {
    'POST /api/payment/prepay/7': route => fulfillJson(route, {
      orderNo: 'E2E-ORDER-7',
      amount: 88,
      currency: 'CNY',
      channel: 'ALIPAY',
      qrCodeImage,
      txnStatus: 'WAIT_BUYER_PAY',
      paymentTip: '请使用支付宝沙箱客户端扫描二维码完成支付'
    }),
    'GET /api/payment/status/7': route => {
      statusRequests += 1
      return fulfillJson(route, {
        paid: false,
        txnStatus: 'WAIT_BUYER_PAY',
        orderStatus: 'PAYMENT_PROCESSING'
      })
    }
  })

  await page.goto('/payment?orderId=7&orderNo=E2E-ORDER-7&amount=88')
  await expect(page.getByRole('heading', { name: '订单支付' })).toBeVisible()
  await expect(page.getByText('等待买家付款')).toBeVisible()
  await expect(page.getByText('请使用支付宝沙箱客户端扫描二维码完成支付')).toBeVisible()
  await expect(page.locator('.qrcode-image')).toBeVisible()
  await expect(page.locator('input[type=file]')).toHaveCount(0)
  await expect(page.getByText('WAIT_BUYER_PAY')).toHaveCount(0)
  await expect(page.getByText('Refresh Status')).toHaveCount(0)

  await page.getByRole('button', { name: '刷新支付状态' }).click()
  await expect.poll(() => statusRequests).toBeGreaterThanOrEqual(1)
  assertClean()
})

test('管理员通过受审计接口纠正支付状态且不再查看付款凭证', async ({ page }) => {
  const assertClean = observePage(page)
  await installSession(page, { id: 1, username: 'browser-admin', role: 'ADMIN' }, 'e2e-admin-token')
  let adjustmentPayload = null
  const paymentDetail = {
    orderId: 7,
    transactionId: 17,
    channel: 'ALIPAY',
    amount: 88,
    currency: 'CNY',
    gatewayTradeNo: null,
    adminRemark: null,
    audits: []
  }
  await installApiMocks(page, {
    'GET /api/order/list': route => fulfillJson(route, [{
      id: 7,
      orderNo: 'E2E-ORDER-7',
      productTitle: '动态支付测试商品',
      buyerNickname: '测试买家',
      sellerNickname: '测试商家',
      quantity: 1,
      totalPrice: 88,
      paymentCurrencySnapshot: 'CNY',
      status: 'PAYMENT_PROCESSING',
      refundStatus: 'NONE'
    }]),
    'GET /api/admin/payments/orders/7': route => fulfillJson(route, paymentDetail),
    'PUT /api/admin/payments/orders/7': async (route, request) => {
      adjustmentPayload = request.postDataJSON()
      await fulfillJson(route, {
        ...paymentDetail,
        gatewayTradeNo: adjustmentPayload.gatewayTradeNo,
        adminRemark: adjustmentPayload.adminRemark,
        audits: [{ id: 1, adminUserId: 1, beforeJson: '{}', afterJson: '{}', createTime: '2026-07-17 10:00:00' }]
      })
    }
  })

  await page.goto('/admin/orders')
  await expect(page.getByText('E2E-ORDER-7').first()).toBeVisible()
  await page.getByRole('button', { name: '支付纠正' }).click()
  await expect(page.getByText('支付纠正与审计')).toBeVisible()
  await expect(page.getByText('查看付款凭证')).toHaveCount(0)

  await page.locator('.adjustment-form .el-form-item').filter({ hasText: '网关交易号' }).locator('input').fill('sandbox-trade-7')
  await page.locator('.adjustment-form textarea').fill('浏览器回归测试')
  await page.getByRole('button', { name: '保存并写入审计' }).click()
  await expect.poll(() => adjustmentPayload).not.toBeNull()
  expect(adjustmentPayload).toEqual({
    transactionStatus: null,
    orderPaymentStatus: null,
    refundStatus: null,
    gatewayTradeNo: 'sandbox-trade-7',
    adminRemark: '浏览器回归测试'
  })
  await expect(page.getByText('修改审计')).toBeVisible()
  assertClean()
})
