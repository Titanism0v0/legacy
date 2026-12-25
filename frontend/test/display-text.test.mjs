import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

async function loadDisplayModule() {
  const source = await readFile(new URL('../src/utils/displayText.js', import.meta.url), 'utf8')
  return import(`data:text/javascript;charset=utf-8,${encodeURIComponent(source)}`)
}

test('status helpers map API enums to Chinese without mutating input', async () => {
  const display = await loadDisplayModule()
  const input = ' pending_payment '

  assert.equal(display.getOrderStatusText(input), '待付款')
  assert.equal(input, ' pending_payment ')
  assert.equal(display.getOrderStatusText('PAYMENT_PROCESSING'), '支付处理中')
  assert.equal(display.getPaymentStatusText('WAIT_BUYER_PAY'), '等待买家付款')
  assert.equal(display.getCustomsStatusText('PENDING_DECLARATION'), '待申报')
  assert.equal(display.getRefundStatusText('REFUND_APPROVED'), '退款已通过')
  assert.equal(display.getAuditStatusText('PENDING'), '待审核')
  assert.equal(display.getAuditStatusText('UNSUBMITTED'), '未提交')
  assert.equal(display.getRoleText('SELLER'), '商家')
  assert.equal(display.getTaxModeText('CBEC_PREFERENTIAL'), '跨境零售进口优惠口径')
})

test('all exported map values are non-empty Chinese display strings', async () => {
  const display = await loadDisplayModule()
  for (const mapName of [
    'ORDER_STATUS_TEXT', 'PAYMENT_STATUS_TEXT', 'REFUND_STATUS_TEXT',
    'CUSTOMS_STATUS_TEXT', 'AUDIT_STATUS_TEXT', 'ROLE_TEXT', 'TAX_MODE_TEXT'
  ]) {
    const entries = Object.entries(display[mapName])
    assert.ok(entries.length > 0, `${mapName} should not be empty`)
    for (const [key, value] of entries) {
      assert.match(key, /^[A-Z0-9_]+$/)
      assert.equal(typeof value, 'string')
      assert.ok(value.trim().length > 0)
    }
  }
})

test('empty and unknown values use safe Chinese fallbacks', async () => {
  const display = await loadDisplayModule()

  assert.equal(display.getOrderStatusText('UNEXPECTED_GATEWAY_VALUE'), '未知状态')
  assert.equal(display.getOrderStatusText(''), '-')
  assert.equal(display.getOrderStatusText(null), '-')
  assert.equal(display.getOrderStatusText(undefined), '-')
})
