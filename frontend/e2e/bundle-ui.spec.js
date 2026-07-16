const { test, expect } = require('@playwright/test')
const { fulfillJson, installApiMocks, installSession, observePage } = require('./support')

test('product detail keeps its Element UI controls after on-demand registration', async ({ page }) => {
  const assertClean = observePage(page)
  await installApiMocks(page, {
    'GET /api/product/detail/1': route => fulfillJson(route, {
      id: 1,
      title: '浏览器回归商品',
      description: '用于验证按需组件和商品详情布局。',
      price: 88,
      currency: 'CNY',
      stock: 6,
      categoryName: '数码配件',
      shippingAddress: '浙江杭州',
      image: '/placeholder.svg',
      sellerId: 9,
      sellerNickname: '演示商家'
    }),
    'GET /api/product/detail/1/recommendations': route => fulfillJson(route, []),
    'GET /api/order/estimate': route => fulfillJson(route, {
      subtotalPrice: 88,
      internationalShippingFee: 0,
      insuranceFee: 0,
      taxEstimatedAmount: 0,
      totalPrice: 88,
      currency: 'CNY',
      taxMode: 'GENERAL_TRADE',
      ruleSummary: { originLabel: '中国大陆' }
    })
  })

  await page.goto('/product/1')
  await expect(page.getByRole('heading', { name: '浏览器回归商品' })).toBeVisible()
  await expect(page.getByRole('button', { name: '加入购物车' })).toBeVisible()
  await expect(page.getByText('用于验证按需组件和商品详情布局。')).toBeVisible()
  assertClean()
})

test('admin ECharts workbench renders only after its protected route is opened', async ({ page }) => {
  const assertClean = observePage(page)
  await installSession(page, { id: 1, username: 'browser-admin', role: 'ADMIN' }, 'e2e-admin-token')
  await installApiMocks(page, {
    'GET /api/admin/dashboard/overview': route => fulfillJson(route, {
      summary: { orderCount: 2, orderAmount: 188, highRiskProductCount: 0 },
      orderStatusBreakdown: [{ status: 'PENDING_PAYMENT', orderCount: 2 }],
      orderTrend: [
        { dateValue: '2026-07-15', dateLabel: '07-15', orderCount: 1, orderAmount: 88 },
        { dateValue: '2026-07-16', dateLabel: '07-16', orderCount: 1, orderAmount: 100 }
      ],
      range: { days: 7, allTime: false }
    })
  })

  await page.goto('/admin/workbench')
  await expect(page.getByRole('heading', { name: '管理工作台' })).toBeVisible()
  await expect(page.locator('.trend-chart canvas')).toBeVisible()
  assertClean()
})

test('seller Chart.js overview renders only after its protected route is opened', async ({ page }) => {
  const assertClean = observePage(page)
  await installSession(page, { id: 9, username: 'browser-seller', role: 'SELLER' }, 'e2e-seller-token')
  await installApiMocks(page, {
    'GET /api/seller/dashboard/overview': route => fulfillJson(route, {
      summary: {
        orderCount: 2,
        orderAmount: 188,
        pendingShipmentCount: 1,
        activeFulfillmentCount: 1,
        customsPendingCount: 0,
        refundOrderCount: 0
      },
      statusBreakdown: [{ status: 'PENDING_SHIPMENT', orderCount: 1 }],
      dailyTrend: [
        { dateValue: '2026-07-15', dateLabel: '07-15', orderCount: 1, orderAmount: 88 },
        { dateValue: '2026-07-16', dateLabel: '07-16', orderCount: 1, orderAmount: 100 }
      ],
      topProducts: [],
      recentOrders: [],
      range: { days: 7, allTime: false }
    })
  })

  await page.goto('/seller/overview')
  await expect(page.getByRole('heading', { name: '销售总览' })).toBeVisible()
  await expect(page.locator('.chart-box canvas').first()).toBeVisible()
  assertClean()
})
