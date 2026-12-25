import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

test('buyer and seller deletion is role-local while admin uses audited payment correction', async () => {
  const buyer = await readFile(new URL('../src/views/Orders.vue', import.meta.url), 'utf8')
  const seller = await readFile(new URL('../src/views/seller/OrderManage.vue', import.meta.url), 'utf8')
  const admin = await readFile(new URL('../src/views/admin/OrderManage.vue', import.meta.url), 'utf8')
  const api = await readFile(new URL('../src/api/index.js', import.meta.url), 'utf8')

  for (const source of [buyer, seller]) {
    assert.match(source, /只会从当前账号的列表中隐藏/)
    assert.match(source, /await orderApi\.deleteOrder\(id\)/)
    assert.match(source, /await this\.loadOrders\(\)/)
  }

  assert.doesNotMatch(admin, /batchDelete|deleteOrder|paymentProof/)
  assert.match(admin, /adminPaymentApi\.getByOrder\(order\.id\)/)
  assert.match(admin, /adminPaymentApi\.adjust\(this\.currentOrder\.id, payload\)/)
  assert.match(api, /getByOrder\(orderId\)[\s\S]*axios\.get\(`\/admin\/payments\/orders\/\$\{orderId\}`\)/)
  assert.match(api, /adjust\(orderId, data\)[\s\S]*axios\.put\(`\/admin\/payments\/orders\/\$\{orderId\}`, data\)/)

  const payload = admin.match(/const payload = \{([\s\S]*?)\n\s*\}/)
  assert.ok(payload)
  for (const field of ['transactionStatus', 'orderPaymentStatus', 'refundStatus', 'gatewayTradeNo', 'adminRemark']) {
    assert.match(payload[1], new RegExp(`${field}:`))
  }
  for (const field of ['amount:', 'currency:', 'orderNo:', 'channel:', 'buyerId:', 'sellerId:']) {
    assert.doesNotMatch(payload[1], new RegExp(field))
  }
})
