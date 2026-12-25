# Frontend Chinese Copy Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace all user-visible fixed English copy with consistent Chinese while keeping backend/API enum values unchanged.

**Architecture:** A dependency-free display helper owns all enum-to-Chinese mappings and safe fallbacks. Vue components use the helper for dynamic state and Chinese literals for page-specific copy; a static test scans template/message surfaces with a narrow business-data whitelist to prevent regressions.

**Tech Stack:** Vue 2, Element UI, JavaScript ES modules, Node test runner, Playwright, Spring Boot/JUnit for public payment tips.

---

## Execution order with the payment-removal plan

Execute Tasks 1-5 of `2026-07-17-remove-legacy-qr-payment.md`, then Tasks 1-2 below together with payment-removal Tasks 6-7. Execute Task 3 below before the payment-removal plan's full verification task. This order prevents translating controls that are about to be deleted.

## Task 1: Centralize Chinese display mappings

**Files:**

- Create: `frontend/src/utils/displayText.js`
- Create: `frontend/test/display-text.test.mjs`

- [ ] **Step 1: Write failing mapping tests**

Create tests importing the helper and asserting representative values plus every key exported by its maps:

```javascript
assert.equal(getOrderStatusText('PENDING_PAYMENT'), '待付款')
assert.equal(getOrderStatusText('PAYMENT_PROCESSING'), '支付处理中')
assert.equal(getPaymentStatusText('WAIT_BUYER_PAY'), '等待买家付款')
assert.equal(getCustomsStatusText('PENDING_DECLARATION'), '待申报')
assert.equal(getRefundStatusText('REFUND_APPROVED'), '退款已通过')
assert.equal(getOrderStatusText('UNEXPECTED_GATEWAY_VALUE'), '未知状态')
assert.equal(getOrderStatusText(''), '-')
assert.equal(getOrderStatusText(null), '-')
```

Store the input before each call and assert it is unchanged.

- [ ] **Step 2: Run the unit test and verify RED**

```powershell
npm.cmd --prefix frontend run test:unit
```

Expected: FAIL because `displayText.js` does not exist.

- [ ] **Step 3: Implement the pure mapping helper**

Export frozen maps for order, payment, refund, customs, audit, role and tax mode. Implement one internal fallback:

```javascript
function display(map, value) {
  if (value === null || value === undefined || String(value).trim() === '') return '-'
  return map[String(value).trim().toUpperCase()] || '未知状态'
}
```

Export named functions `getOrderStatusText`, `getPaymentStatusText`, `getRefundStatusText`, `getCustomsStatusText`, `getAuditStatusText`, `getRoleText`, and `getTaxModeText`. Do not translate or mutate API payloads.

- [ ] **Step 4: Run the unit tests and verify GREEN**

```powershell
npm.cmd --prefix frontend run test:unit
```

Expected: PASS including null and unknown fallbacks.

- [ ] **Step 5: Commit the mapping unit**

```powershell
git add frontend/src/utils/displayText.js frontend/test/display-text.test.mjs
git commit -m "feat: centralize Chinese status labels"
```

## Task 2: Translate user, seller, administrator and payment surfaces

**Files:**

- Modify: `frontend/src/views/Orders.vue`
- Modify: `frontend/src/views/Payment.vue`
- Modify: `frontend/src/views/seller/OrderManage.vue`
- Modify: `frontend/src/views/admin/OrderManage.vue`
- Modify: other `frontend/src/**/*.vue` files identified by the scan
- Modify: `src/main/java/com/overseas/purchase/service/PaymentService.java`
- Create: `src/test/java/com/overseas/purchase/service/PaymentServicePublicTipTest.java`
- Create: `frontend/test/chinese-ui-copy.test.mjs`

- [ ] **Step 1: Write failing public-tip and visible-copy tests**

Test PaymentService tip behavior through a dynamic prepay result or a package-visible extracted helper, asserting:

```java
assertThat(result.get("paymentTip")).isEqualTo("请使用支付宝沙箱客户端扫描二维码完成支付");
```

Create a Node scan over Vue `<template>` blocks and string arguments to `$message`, `$confirm` and `$prompt`. It must reject the exact existing phrases including `My Orders`, `Pending Payment`, `Fee Details`, `Payment`, `Refresh Status`, `Order Detail`, `Contact Seller`, `Scan the QR code`, and `Failed to refresh payment status`.

- [ ] **Step 2: Run focused tests and verify RED**

```powershell
mvn -Dtest=PaymentServicePublicTipTest test
npm.cmd --prefix frontend run test:unit
```

Expected: FAIL and report the existing English copy.

- [ ] **Step 3: Translate critical order/payment pages**

Replace all fixed copy in `Orders.vue` and `Payment.vue` with the approved Chinese text. Import centralized functions for dynamic values. Examples:

```javascript
import {
  getOrderStatusText,
  getPaymentStatusText,
  getRefundStatusText,
  getCustomsStatusText,
  getTaxModeText
} from '@/utils/displayText'
```

The status display must call these functions rather than `return map[status] || status`. Keep raw values in `v-if` comparisons and API requests.

- [ ] **Step 4: Translate seller and administrator pages**

Reuse the same mapping helper in seller/admin orders and any dashboard/detail table that currently renders a raw enum. Translate titles, tabs, table headers, buttons, confirmations, empty states, placeholders, accessibility alternative text and user messages. Remove duplicate local state maps when the centralized helper covers them.

- [ ] **Step 5: Translate remaining Vue user surfaces**

Run the copy scanner, inspect each hit, and translate only user-visible fixed text. Add a whitelist entry only for a named brand/model, currency code, order/logistics identifier, or required technical abbreviation. Every whitelist entry includes a one-line reason in the test data.

- [ ] **Step 6: Translate backend public payment tips**

Change PaymentService tips to:

```java
if (CHANNEL_ALIPAY.equalsIgnoreCase(channel)) {
    return "请使用支付宝沙箱客户端扫描二维码完成支付";
}
if ("WECHAT_NATIVE".equalsIgnoreCase(channel)) {
    return "请使用微信扫描二维码完成支付";
}
return "支付方式暂不可用，请稍后重试";
```

Do not change channel enums or public error sanitization.

- [ ] **Step 7: Run focused tests and verify GREEN**

```powershell
mvn -Dtest=PaymentServicePublicTipTest test
npm.cmd --prefix frontend run test:unit
npm.cmd --prefix frontend run lint
```

Expected: PASS; the scanner reports no unapproved user-visible English.

- [ ] **Step 8: Commit the translated surfaces**

```powershell
git add frontend/src frontend/test/chinese-ui-copy.test.mjs src/main/java/com/overseas/purchase/service/PaymentService.java src/test/java/com/overseas/purchase/service/PaymentServicePublicTipTest.java
git commit -m "feat: unify user-facing copy in Chinese"
```

## Task 3: Build and browser-verify Chinese UI

**Files:**

- Modify: `frontend/e2e/payment-order.spec.js`
- Modify: other affected `frontend/e2e/*.spec.js`
- Modify: `deploy/smoke-test.md`

- [ ] **Step 1: Update E2E assertions to Chinese**

Assert the buyer orders page and payment dialog contain `我的订单`, `费用明细`, `订单支付`, `等待买家付款`, and `刷新支付状态`. Assert they do not contain the English phrases rejected by the unit scanner or raw enum text.

- [ ] **Step 2: Run E2E and production build**

```powershell
npm.cmd --prefix frontend run test:e2e
npm.cmd --prefix frontend run build
```

Expected: all browser tests and build pass; existing bundle warnings are reported but do not hide failures.

- [ ] **Step 3: Run full repository verification**

```powershell
mvn test
npm.cmd --prefix frontend run test:unit
npm.cmd --prefix frontend run lint
docker compose -f deploy/docker-compose.yml --env-file deploy/.env.example config --quiet
git diff --check
```

Expected: all commands exit 0.

- [ ] **Step 4: Verify in the real local browser**

Start the isolated local backend and frontend. Check buyer orders/payment/detail, seller orders/detail, administrator orders/users/community, login/register, home/product/community/cross-border pages, and error/empty states. Confirm no raw order/payment/refund/customs enum appears.

- [ ] **Step 5: Document the smoke result and commit**

Add a smoke-test item requiring all user-visible copy and states to be Chinese while business data remains original. Record exact automated results in the final acceptance note.

```powershell
git add frontend/e2e deploy/smoke-test.md
git commit -m "test: verify Chinese UI copy"
```
