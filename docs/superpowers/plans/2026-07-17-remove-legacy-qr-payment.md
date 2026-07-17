# Remove Legacy QR Payment Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Remove every executable fixed-QR/manual-proof payment path while preserving auditable historical records, adding role-specific order hiding, restricted administrator payment corrections, and reversible seven-day private-file quarantine.

**Architecture:** Dynamic payment creation is restricted to explicitly configured Alipay or WeChat providers and fails closed for unsupported channels. Historical `LEGACY_QR` rows remain data, not executable providers; buyer and seller visibility is modeled independently on the order, while administrator corrections are handled by a dedicated transactional service with immutable audit rows. Destructive historical file cleanup is kept outside Flyway and delivered as scoped maintenance SQL plus quarantine/restore scripts.

**Tech Stack:** Java 17, Spring Boot 2.7, MyBatis-Plus, MySQL/Flyway, JUnit 5/Mockito/AssertJ, Vue 2/Element UI, Node test runner, Playwright, Docker Compose, PowerShell and Bash maintenance scripts.

---

## File map

New backend files have one responsibility each:

- `src/main/resources/db/migration/V5__remove_legacy_qr_runtime.sql`: additive schema for per-role visibility, administrator remarks, and immutable payment audit records.
- `src/main/java/com/overseas/purchase/entity/PaymentTxnAdminAudit.java`: persistence model for one administrator payment change.
- `src/main/java/com/overseas/purchase/mapper/PaymentTxnAdminAuditMapper.java`: MyBatis-Plus mapper for audit rows.
- `src/main/java/com/overseas/purchase/dto/AdminPaymentAdjustmentRequest.java`: allowlisted administrator input.
- `src/main/java/com/overseas/purchase/dto/AdminPaymentDetailDTO.java`: sanitized administrator payment view.
- `src/main/java/com/overseas/purchase/service/AdminPaymentService.java`: validation, atomic correction, and audit creation.
- `src/main/java/com/overseas/purchase/controller/AdminPaymentController.java`: administrator-only detail, update, and audit endpoints.

Existing files are changed in their current areas of responsibility:

- Payment provider selection and runtime: `PaymentProviderFactory.java`, `PaymentService.java`, `LegacyQrPaymentProvider.java`.
- Order visibility: `Order.java`, `OrderDTO.java`, `OrderMapper.java`, `OrderMapper.xml`, `OrderService.java`, `OrderController.java`.
- KYC/private files: `UserController.java`, `UserService.java`, `UploadController.java`, `PrivateUploadService.java`.
- Frontend payment/KYC/role actions: `frontend/src/api/index.js`, `frontend/src/views/Orders.vue`, `frontend/src/views/Payment.vue`, `frontend/src/views/UserProfile.vue`, `frontend/src/views/seller/OrderManage.vue`, `frontend/src/views/admin/UserManage.vue`, `frontend/src/views/admin/OrderManage.vue`.
- Maintenance artifacts: scoped SQL under `database/`, Windows quarantine scripts under `scripts/`, Linux quarantine scripts under `deploy/scripts/`.
- Configuration and operations: `application.yml`, `deploy/.env.example`, `deploy/docker-compose.yml`, deployment documentation and smoke tests.

## Task 1: Add role visibility and payment audit schema

**Files:**

- Create: `src/main/resources/db/migration/V5__remove_legacy_qr_runtime.sql`
- Create: `src/main/java/com/overseas/purchase/entity/PaymentTxnAdminAudit.java`
- Create: `src/main/java/com/overseas/purchase/mapper/PaymentTxnAdminAuditMapper.java`
- Modify: `src/main/java/com/overseas/purchase/entity/Order.java`
- Modify: `src/main/java/com/overseas/purchase/entity/PaymentTxn.java`
- Modify: `src/main/resources/db/schema.sql`
- Test: `src/test/java/com/overseas/purchase/config/FlywayMigrationTest.java`

- [ ] **Step 1: Write the failing Flyway assertions**

Update `FlywayMigrationTest` to require V5 and five applied versions:

```java
assertNotNull(getClass().getResource("/db/migration/V5__remove_legacy_qr_runtime.sql"));
assertEquals(5, emptyDatabase.migrate().migrationsExecuted);
assertApplied(emptyDatabase.info(), "5");
```

After migration, query `information_schema.COLUMNS` and `information_schema.TABLES` to assert `order.buyer_hidden`, `order.seller_hidden`, `payment_txn.admin_remark`, and `payment_txn_admin_audit` exist.

- [ ] **Step 2: Run the migration test and verify RED**

Run:

```powershell
mvn -Dtest=FlywayMigrationTest test
```

Expected: FAIL because V5 is absent and only four migrations execute.

- [ ] **Step 3: Create the additive migration**

Create V5 with idempotent MySQL statements following the V3 `information_schema` pattern. The resulting schema must be equivalent to:

```sql
ALTER TABLE `order`
  ADD COLUMN `buyer_hidden` TINYINT NOT NULL DEFAULT 0,
  ADD COLUMN `seller_hidden` TINYINT NOT NULL DEFAULT 0;

ALTER TABLE `payment_txn`
  ADD COLUMN `admin_remark` VARCHAR(500) NULL;

CREATE TABLE `payment_txn_admin_audit` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `payment_txn_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `admin_user_id` BIGINT NOT NULL,
  `action` VARCHAR(32) NOT NULL,
  `before_json` VARCHAR(2000) NOT NULL,
  `after_json` VARCHAR(2000) NOT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_payment_txn_id` (`payment_txn_id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_admin_user_id` (`admin_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

Do not update existing rows and do not delete data in V5.

- [ ] **Step 4: Map the new schema**

Add fields to `Order`:

```java
private Integer buyerHidden;
private Integer sellerHidden;
```

Add to `PaymentTxn`:

```java
private String adminRemark;
```

Create `PaymentTxnAdminAudit` with `@TableName("payment_txn_admin_audit")`, an auto-increment ID, the seven columns above, and `LocalDateTime createTime`. Create a `BaseMapper<PaymentTxnAdminAudit>` mapper. Mirror the additive columns/table in `schema.sql`.

- [ ] **Step 5: Run Flyway tests and verify GREEN**

Run:

```powershell
mvn -Dtest=FlywayMigrationTest test
```

Expected: PASS; when `FLYWAY_IT_JDBC_URL` is set, empty and legacy disposable schemas both end at version 5 with zero skipped tests.

- [ ] **Step 6: Commit the schema unit**

```powershell
git add src/main/resources/db/migration/V5__remove_legacy_qr_runtime.sql src/main/resources/db/schema.sql src/main/java/com/overseas/purchase/entity/Order.java src/main/java/com/overseas/purchase/entity/PaymentTxn.java src/main/java/com/overseas/purchase/entity/PaymentTxnAdminAudit.java src/main/java/com/overseas/purchase/mapper/PaymentTxnAdminAuditMapper.java src/test/java/com/overseas/purchase/config/FlywayMigrationTest.java
git commit -m "feat: add payment history governance schema"
```

## Task 2: Make dynamic providers fail closed and archive legacy transactions

**Files:**

- Delete: `src/main/java/com/overseas/purchase/service/payment/LegacyQrPaymentProvider.java`
- Modify: `src/main/java/com/overseas/purchase/service/payment/PaymentProviderFactory.java`
- Modify: `src/main/java/com/overseas/purchase/service/PaymentService.java`
- Create: `src/test/java/com/overseas/purchase/service/payment/PaymentProviderFactoryTest.java`
- Modify: `src/test/java/com/overseas/purchase/service/PaymentServiceGatewayValidationTest.java`
- Modify: `src/test/java/com/overseas/purchase/controller/OrderControllerLegacyPayEndpointTest.java`

- [ ] **Step 1: Write provider fail-closed tests**

Create tests that inject providers and set `providerType` with `ReflectionTestUtils`:

```java
@Test
void unsupportedProviderNeverFallsBack() {
    PaymentProvider alipay = provider("ALIPAY");
    PaymentProviderFactory factory = new PaymentProviderFactory(List.of(alipay));
    ReflectionTestUtils.setField(factory, "providerType", "LEGACY_QR");
    assertThatThrownBy(factory::currentProvider)
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Configured payment provider is unavailable");
}

@Test
void providerForLegacyHistoryDoesNotUseCurrentProvider() {
    PaymentProviderFactory factory = new PaymentProviderFactory(List.of(provider("ALIPAY")));
    assertThatThrownBy(() -> factory.providerFor("LEGACY_QR"))
        .isInstanceOf(IllegalStateException.class);
}
```

Add PaymentService tests asserting a historical `LEGACY_QR` status response contains `historical=true`, `privateEvidenceAvailable=false`, and does not call `providerFor`. Replace the existing manual-proof success test with a test asserting `confirmPayment` is absent/disabled and never binds an asset.

- [ ] **Step 2: Run focused tests and verify RED**

```powershell
mvn -Dtest=PaymentProviderFactoryTest,PaymentServiceGatewayValidationTest,OrderControllerLegacyPayEndpointTest test
```

Expected: FAIL because the factory still falls back and PaymentService still executes manual proof.

- [ ] **Step 3: Restrict the factory**

Implement a strict lookup:

```java
private static final Set<String> ENABLED_CHANNELS =
        Collections.unmodifiableSet(new HashSet<>(Arrays.asList("ALIPAY", "WECHAT_NATIVE")));

public PaymentProvider currentProvider() {
    String key = normalize(StringUtils.hasText(providerType) ? providerType : "ALIPAY");
    return requireExecutableProvider(key);
}

public PaymentProvider providerFor(String channel) {
    return requireExecutableProvider(normalize(channel));
}

private PaymentProvider requireExecutableProvider(String key) {
    if (!ENABLED_CHANNELS.contains(key)) {
        throw new IllegalStateException("Configured payment provider is unavailable");
    }
    PaymentProvider provider = getProviderMap().get(key);
    if (provider == null) {
        throw new IllegalStateException("Configured payment provider is unavailable");
    }
    return provider;
}
```

Delete `LegacyQrPaymentProvider`.

- [ ] **Step 4: Remove executable manual payment behavior**

In `PaymentService`:

- remove `UserMapper` and `PrivateUploadService` dependencies after removing all fixed-QR use;
- make `prepay` always call an executable provider and always build a gateway transaction;
- delete `confirmPayment`, `buildLegacyTxn`, `requiresPaymentProof`, KYC asset parsing, `asset:` helpers, manual refund fallback, and seller receiver-name logic;
- reject refund for `LEGACY_QR` with `IllegalStateException("Historical payment requires administrator review")`;
- skip gateway sync for any channel outside `ALIPAY`/`WECHAT_NATIVE`;
- for historical status, return:

```java
result.put("historical", "LEGACY_QR".equalsIgnoreCase(txn.getChannel()));
result.put("privateEvidenceAvailable", false);
result.put("paymentTip", historical ? "Historical manual payment record" : resolvePaymentTip(txn.getChannel()));
```

The dynamic prepay response keeps `qrCodeUrl` and generated `qrCodeImage` but no longer emits `requiresPaymentProof`, `sellerPaymentQrAssetId`, or `receiverName`.

Fix WeChat notification processing so it always passes the actual WeChat channel rather than checking for legacy fallback.

- [ ] **Step 5: Make the compatibility route inert**

Keep `POST /order/confirm-payment/{id}` for one compatibility release, but do not call a service. Return a stable disabled result:

```java
return Result.error(410, "Manual payment proof is no longer supported");
```

Update `OrderControllerLegacyPayEndpointTest` to expect HTTP 200 with JSON `code=410` for this route and verify no service interaction.

- [ ] **Step 6: Run focused tests and verify GREEN**

```powershell
mvn -Dtest=PaymentProviderFactoryTest,PaymentServiceGatewayValidationTest,OrderControllerLegacyPayEndpointTest,PaymentControllerPrepayTest test
```

Expected: PASS; no test creates or confirms a fixed QR transaction.

- [ ] **Step 7: Commit dynamic-only payment runtime**

```powershell
git add src/main/java/com/overseas/purchase/service/payment src/main/java/com/overseas/purchase/service/PaymentService.java src/main/java/com/overseas/purchase/controller/OrderController.java src/test/java/com/overseas/purchase/service/payment/PaymentProviderFactoryTest.java src/test/java/com/overseas/purchase/service/PaymentServiceGatewayValidationTest.java src/test/java/com/overseas/purchase/controller/OrderControllerLegacyPayEndpointTest.java
git commit -m "refactor: remove executable fixed QR payments"
```

## Task 3: Stop collecting payment QR and proof assets

**Files:**

- Modify: `src/main/java/com/overseas/purchase/controller/UploadController.java`
- Modify: `src/main/java/com/overseas/purchase/controller/UserController.java`
- Modify: `src/main/java/com/overseas/purchase/service/PrivateUploadService.java`
- Modify: `src/main/java/com/overseas/purchase/service/UserService.java`
- Modify: `src/test/java/com/overseas/purchase/controller/UploadControllerSecurityTest.java`
- Modify: `src/test/java/com/overseas/purchase/service/PrivateUploadServiceTest.java`
- Modify: `src/test/java/com/overseas/purchase/service/UserServiceKycAssetTest.java`

- [ ] **Step 1: Write failing upload and KYC tests**

Add MockMvc assertions:

```java
mockMvc.perform(multipart("/upload/kyc").file(png)
        .param("assetType", "KYC_PAYMENT_QR").requestAttr("userId", 10L))
    .andExpect(jsonPath("$.code").value(410));

mockMvc.perform(multipart("/upload/payment-proof").file(png).requestAttr("userId", 10L))
    .andExpect(jsonPath("$.code").value(410));
```

Change the KYC service test to call:

```java
service.submitKyc(10L, 101L, "verified source", "remark");
verify(privateUploadService).bindSellerKycIdentity(101L, 10L);
assertThat(seller.getKycFiles())
    .contains("\"identityAssetId\":101")
    .doesNotContain("paymentQrAssetId");
```

Add a service test that `savePrivate(..., KYC_PAYMENT_QR, ...)` and `savePrivate(..., PAYMENT_PROOF, ...)` throw `IllegalArgumentException` before writing a file.

- [ ] **Step 2: Run focused tests and verify RED**

```powershell
mvn -Dtest=UploadControllerSecurityTest,PrivateUploadServiceTest,UserServiceKycAssetTest test
```

Expected: FAIL because both asset types are still accepted and KYC still requires a payment QR.

- [ ] **Step 3: Disable legacy private upload routes**

In `UploadController`, accept only `KYC_IDENTITY` at `/upload/kyc`. Return `Result.error(410, "This private asset type is no longer accepted")` for `KYC_PAYMENT_QR`, and return the same code from `/upload/payment-proof` without reading or saving the file.

In `PrivateUploadService`, keep the legacy constants only for historical authorization/cleanup identification, but change `isKnownType` to return true only for `KYC_IDENTITY`. Remove `bindPaymentProof`, `requireBoundSellerPaymentQr`, and seller-payment-QR order access. Replace `bindSellerKyc` with:

```java
@Transactional(rollbackFor = Exception.class)
public void bindSellerKycIdentity(Long identityAssetId, Long sellerId) {
    UploadAsset identity = requireOwnedUnbound(identityAssetId, sellerId, KYC_IDENTITY);
    bind(identity, SELLER_KYC, sellerId);
}
```

Historical `PAYMENT_PROOF` remains readable by the authorized order parties until cleanup marks it deleted.

- [ ] **Step 4: Simplify KYC submission**

Change the service signature to:

```java
public void submitKyc(Long userId, Long identityAssetId,
                      String sourceDescription, String remark)
```

Require only identity and source description, bind only the identity, and serialize only `identityAssetId` and `sourceDescription`. In `UserController`, reject a supplied `paymentQrAssetId` with code 410, then call the new service signature.

- [ ] **Step 5: Run focused tests and verify GREEN**

```powershell
mvn -Dtest=UploadControllerSecurityTest,PrivateUploadServiceTest,UserServiceKycAssetTest,UserControllerSecurityTest test
```

Expected: PASS; identity KYC still works and both retired types are rejected.

- [ ] **Step 6: Commit private input retirement**

```powershell
git add src/main/java/com/overseas/purchase/controller/UploadController.java src/main/java/com/overseas/purchase/controller/UserController.java src/main/java/com/overseas/purchase/service/PrivateUploadService.java src/main/java/com/overseas/purchase/service/UserService.java src/test/java/com/overseas/purchase/controller/UploadControllerSecurityTest.java src/test/java/com/overseas/purchase/service/PrivateUploadServiceTest.java src/test/java/com/overseas/purchase/service/UserServiceKycAssetTest.java
git commit -m "feat: retire manual payment private uploads"
```

## Task 4: Implement buyer and seller independent hiding

**Files:**

- Modify: `src/main/java/com/overseas/purchase/dto/OrderDTO.java`
- Modify: `src/main/java/com/overseas/purchase/mapper/OrderMapper.java`
- Modify: `src/main/resources/mapper/OrderMapper.xml`
- Modify: `src/main/java/com/overseas/purchase/service/OrderService.java`
- Modify: `src/main/java/com/overseas/purchase/controller/OrderController.java`
- Create: `src/test/java/com/overseas/purchase/service/OrderServiceVisibilityTest.java`
- Modify: `src/test/java/com/overseas/purchase/controller/OrderControllerReadAccessTest.java`

- [ ] **Step 1: Write failing role visibility tests**

Cover four service behaviors:

```java
service.hideOrderForActor(7L, 20L, "BUYER");
assertThat(order.getBuyerHidden()).isEqualTo(1);
assertThat(order.getSellerHidden()).isEqualTo(0);

service.hideOrderForActor(7L, 30L, "SELLER");
assertThat(order.getSellerHidden()).isEqualTo(1);

assertThatThrownBy(() -> service.hideOrderForActor(7L, 99L, "BUYER"))
    .hasMessage("No permission");
assertThatThrownBy(() -> service.hideOrderForActor(7L, 1L, "ADMIN"))
    .hasMessage("Administrators cannot hide financial orders");
```

Controller tests must verify buyer and seller DELETE requests call `hideOrderForActor`, while administrator batch DELETE returns 403 and does not call `deleteById`.

- [ ] **Step 2: Run focused tests and verify RED**

```powershell
mvn -Dtest=OrderServiceVisibilityTest,OrderControllerReadAccessTest test
```

Expected: FAIL because only administrators can currently perform a global logical delete.

- [ ] **Step 3: Add role-aware list filtering**

Extend mapper signature:

```java
List<OrderDTO> selectOrderList(@Param("buyerId") Long buyerId,
                               @Param("sellerId") Long sellerId,
                               @Param("status") String status,
                               @Param("viewerRole") String viewerRole);
```

Add mapped columns and filters:

```xml
<result column="buyer_hidden" property="buyerHidden"/>
<result column="seller_hidden" property="sellerHidden"/>
...
<if test="viewerRole == 'BUYER' or viewerRole == 'USER'">AND o.buyer_hidden = 0</if>
<if test="viewerRole == 'SELLER'">AND o.seller_hidden = 0</if>
```

Administrators pass `ADMIN` and receive all non-global-deleted rows. Include both fields in `Order`, `OrderDTO`, and `OrderColumns`.

- [ ] **Step 4: Enforce detail and payment visibility**

Add `OrderService.canActorSee(OrderDTO order, Long userId, String role)` and entity equivalent. An actor is denied if their own hidden flag is 1; administrators remain allowed. Use this check in order detail, insight, status flow, PaymentService prepay/status, and private payment-proof historical authorization.

- [ ] **Step 5: Replace global delete with actor hiding**

Implement:

```java
@Transactional
public void hideOrderForActor(Long orderId, Long userId, String role) {
    Order order = requireActiveOrder(orderId);
    if ("SELLER".equals(role) && userId.equals(order.getSellerId())) {
        order.setSellerHidden(1);
    } else if (("BUYER".equals(role) || "USER".equals(role))
            && userId.equals(order.getBuyerId())) {
        order.setBuyerHidden(1);
    } else if ("ADMIN".equals(role)) {
        throw new RuntimeException("Administrators cannot hide financial orders");
    } else {
        throw new RuntimeException("No permission");
    }
    orderMapper.updateById(order);
}
```

`DELETE /order/{id}` passes authenticated actor information. Remove or disable `/order/batch`; remove `OrderService.deleteOrder` from public business use.

- [ ] **Step 6: Run focused tests and verify GREEN**

```powershell
mvn -Dtest=OrderServiceVisibilityTest,OrderControllerReadAccessTest,PrivateFileControllerAccessTest,PaymentServiceGatewayValidationTest test
```

Expected: PASS; each role can hide only its own view and hidden actors cannot retrieve payment data.

- [ ] **Step 7: Commit role visibility**

```powershell
git add src/main/java/com/overseas/purchase/entity/Order.java src/main/java/com/overseas/purchase/dto/OrderDTO.java src/main/java/com/overseas/purchase/mapper/OrderMapper.java src/main/resources/mapper/OrderMapper.xml src/main/java/com/overseas/purchase/service/OrderService.java src/main/java/com/overseas/purchase/service/PaymentService.java src/main/java/com/overseas/purchase/service/PrivateUploadService.java src/main/java/com/overseas/purchase/controller/OrderController.java src/test/java/com/overseas/purchase/service/OrderServiceVisibilityTest.java src/test/java/com/overseas/purchase/controller/OrderControllerReadAccessTest.java
git commit -m "feat: add per-role order hiding"
```

## Task 5: Add restricted administrator payment correction

**Files:**

- Create: `src/main/java/com/overseas/purchase/dto/AdminPaymentAdjustmentRequest.java`
- Create: `src/main/java/com/overseas/purchase/dto/AdminPaymentDetailDTO.java`
- Create: `src/main/java/com/overseas/purchase/service/AdminPaymentService.java`
- Create: `src/main/java/com/overseas/purchase/controller/AdminPaymentController.java`
- Create: `src/test/java/com/overseas/purchase/service/AdminPaymentServiceTest.java`
- Create: `src/test/java/com/overseas/purchase/controller/AdminPaymentControllerTest.java`

- [ ] **Step 1: Write failing allowlist and audit tests**

Define request properties `transactionStatus`, `orderPaymentStatus`, `refundStatus`, `gatewayTradeNo`, and `adminRemark`. Test:

```java
AdminPaymentAdjustmentRequest request = new AdminPaymentAdjustmentRequest();
request.setTransactionStatus("SUCCESS");
request.setOrderPaymentStatus("PAID");
request.setGatewayTradeNo("GW-REVIEWED-1");
request.setAdminRemark("verified against gateway console");

service.adjust(orderId, request, 1L);

verify(paymentTxnMapper).updateById(txn);
verify(orderMapper).updateById(order);
verify(auditMapper).insert(argThat(audit ->
    audit.getBeforeJson().contains("WAIT_BUYER_PAY")
        && audit.getAfterJson().contains("SUCCESS")
        && audit.getAdminUserId().equals(1L)));
```

Also test invalid status, over-500-character remark, blank adjustment, missing transaction, and non-admin controller access. Verify invalid requests perform no updates and create no audit.

- [ ] **Step 2: Run focused tests and verify RED**

```powershell
mvn -Dtest=AdminPaymentServiceTest,AdminPaymentControllerTest test
```

Expected: FAIL because the service, DTOs, and controller do not exist.

- [ ] **Step 3: Implement DTOs and allowlists**

Use fixed immutable sets matching existing state machines:

```java
private static final Set<String> TXN_STATUSES = Set.of(
    "WAIT_BUYER_PAY", "NOTPAY", "USERPAYING", "SUCCESS", "CLOSED",
    "VERIFY_FAILED", "SUBMITTED", "PROCESSING", "MANUAL_REVIEW");
private static final Set<String> ORDER_PAYMENT_STATUSES = Set.of(
    "UNPAID", "PROCESSING", "SUBMITTED", "PAID", "REJECTED",
    "CANCELLED", "REFUND_PENDING");
private static final Set<String> REFUND_STATUSES = Set.of(
    "REFUND_PROCESSING", "REFUND_APPROVED", "REFUND_REJECTED",
    "MANUAL_REVIEW", "SUCCESS");
```

Normalize nonblank inputs to uppercase except gateway number and remark. Reject a request with no changed field. `AdminPaymentDetailDTO` exposes only IDs, channel, allowed status fields, amount/currency as read-only values, gateway trade number, admin remark, and audit entries; it never exposes `notifyRaw`.

- [ ] **Step 4: Implement atomic correction and audit**

Annotate `adjust` with `@Transactional(rollbackFor = Exception.class)`. Load the active order and latest active transaction, validate every field, serialize only the allowlisted before/after maps, update transaction/order, then insert the audit row. When changing to PAID, move an order from `PENDING_PAYMENT` or `PAYMENT_PROCESSING` to `PENDING_SHIPMENT`; never regress an already fulfilled order. Reject UNPAID/PROCESSING corrections for fulfilled orders.

Audit queries order by `create_time DESC, id DESC`. Do not expose update/delete methods for audit rows.

- [ ] **Step 5: Add administrator endpoints**

Create:

```java
@GetMapping("/admin/payments/orders/{orderId}")
public Result<AdminPaymentDetailDTO> detail(...)

@PutMapping("/admin/payments/orders/{orderId}")
public Result<AdminPaymentDetailDTO> adjust(...)
```

Require `role=ADMIN` before calling the service. Return `403` for other roles and use the existing safe public error wrapper for failures.

- [ ] **Step 6: Run focused tests and verify GREEN**

```powershell
mvn -Dtest=AdminPaymentServiceTest,AdminPaymentControllerTest test
```

Expected: PASS, including transaction rollback when audit insertion fails.

- [ ] **Step 7: Commit administrator payment governance**

```powershell
git add src/main/java/com/overseas/purchase/dto/AdminPaymentAdjustmentRequest.java src/main/java/com/overseas/purchase/dto/AdminPaymentDetailDTO.java src/main/java/com/overseas/purchase/service/AdminPaymentService.java src/main/java/com/overseas/purchase/controller/AdminPaymentController.java src/test/java/com/overseas/purchase/service/AdminPaymentServiceTest.java src/test/java/com/overseas/purchase/controller/AdminPaymentControllerTest.java
git commit -m "feat: add audited admin payment corrections"
```

## Task 6: Remove fixed-QR UI and keep dynamic QR behavior

**Files:**

- Modify: `frontend/src/api/index.js`
- Modify: `frontend/src/views/Orders.vue`
- Modify: `frontend/src/views/Payment.vue`
- Modify: `frontend/src/views/UserProfile.vue`
- Modify: `frontend/src/views/admin/UserManage.vue`
- Modify: `frontend/test/private-asset-client.test.mjs`
- Modify: `frontend/e2e/payment-order.spec.js`
- Modify: `frontend/e2e/private-assets.spec.js`

- [ ] **Step 1: Write failing frontend tests for removed controls**

Update Node tests to read component sources and assert:

```javascript
assert.doesNotMatch(ordersSource, /payment-proof|requiresPaymentProof|sellerPaymentQrAssetId/)
assert.doesNotMatch(paymentSource, /confirmPayment|paymentProofAssetId/)
assert.doesNotMatch(profileSource, /KYC_PAYMENT_QR|paymentQrAssetId|收款码/)
assert.doesNotMatch(adminUsersSource, /paymentQrPreviewUrl|查看收款码/)
assert.match(ordersSource, /qrCodeImage/)
assert.match(ordersSource, /startPaymentPolling/)
```

Change the payment E2E fixture to return `channel: 'ALIPAY'`, a data-URL `qrCodeImage`, and `txnStatus: 'WAIT_BUYER_PAY'`; assert a QR image is visible and no proof upload/submit control exists.

- [ ] **Step 2: Run frontend tests and verify RED**

```powershell
npm.cmd --prefix frontend run test:unit
npm.cmd --prefix frontend run test:e2e -- payment-order.spec.js private-assets.spec.js
```

Expected: FAIL because legacy controls and API calls are still present.

- [ ] **Step 3: Simplify buyer payment components**

In `Orders.vue` and `Payment.vue`:

- remove proof state, upload handlers, manual confirmation, seller QR Blob reads, and `requiresPaymentProof` branches;
- always render the gateway-provided `qrCodeImage` when present;
- always poll while an order ID is active;
- show `historical` records with “Historical manual payment record; private evidence has been removed” and no Pay action;
- preserve Blob interceptor behavior for unrelated private assets.

Remove `orderApi.confirmPayment` and the retired payment-proof upload usage from `frontend/src/api/index.js`.

- [ ] **Step 4: Simplify KYC components**

In `UserProfile.vue`, remove payment QR fields, previews, upload, lifecycle cleanup, validation, and payload. Change guidance to identity/source verification and call submit with:

```javascript
await userApi.submitKyc({
  identityAssetId: this.kycForm.identityAssetId,
  sourceDescription: this.kycForm.sourceDescription,
  remark: this.kycRemark
})
```

In administrator `UserManage.vue`, remove historical collection-code parsing and preview UI; retain identity preview and source description.

- [ ] **Step 5: Run frontend tests and verify GREEN**

```powershell
npm.cmd --prefix frontend run test:unit
npm.cmd --prefix frontend run test:e2e -- payment-order.spec.js private-assets.spec.js
```

Expected: PASS; dynamic QR renders, polling remains, and no manual payment input exists.

- [ ] **Step 6: Commit fixed-QR UI removal**

```powershell
git add frontend/src/api/index.js frontend/src/views/Orders.vue frontend/src/views/Payment.vue frontend/src/views/UserProfile.vue frontend/src/views/admin/UserManage.vue frontend/test/private-asset-client.test.mjs frontend/e2e/payment-order.spec.js frontend/e2e/private-assets.spec.js
git commit -m "refactor: remove fixed QR payment UI"
```

## Task 7: Add role deletion and administrator correction UI

**Files:**

- Modify: `frontend/src/api/index.js`
- Modify: `frontend/src/views/Orders.vue`
- Modify: `frontend/src/views/seller/OrderManage.vue`
- Modify: `frontend/src/views/admin/OrderManage.vue`
- Create: `frontend/test/order-governance-client.test.mjs`
- Modify: `frontend/e2e/payment-order.spec.js`

- [ ] **Step 1: Write failing UI/API tests**

Create a Node test that loads Vue component options and asserts:

- buyer `deleteOrder` calls `orderApi.deleteOrder(id)` after a confirmation containing “only hidden from your account”;
- seller has the same action;
- administrator component has no batch/global delete methods;
- admin detail calls `adminPaymentApi.getByOrder(orderId)` and submits only `transactionStatus`, `orderPaymentStatus`, `refundStatus`, `gatewayTradeNo`, `adminRemark`;
- read-only amount, currency, order number, channel, buyer, and seller are not included in the update payload.

- [ ] **Step 2: Run the new test and verify RED**

```powershell
npm.cmd --prefix frontend run test:unit
```

Expected: FAIL because seller deletion and admin payment correction are not implemented and admin still exposes global deletion.

- [ ] **Step 3: Add API methods**

Keep `orderApi.deleteOrder(id)` and remove `batchDeleteOrders`. Add:

```javascript
export const adminPaymentApi = {
  getByOrder(orderId) {
    return axios.get(`/admin/payments/orders/${orderId}`)
  },
  adjust(orderId, data) {
    return axios.put(`/admin/payments/orders/${orderId}`, data)
  }
}
```

- [ ] **Step 4: Add buyer and seller delete controls**

Add a Delete action to both lists. Use the exact confirmation meaning:

```javascript
await this.$confirm(
  'This order will only be hidden from your account. The other party and administrators can still view it.',
  'Hide order',
  { type: 'warning' }
)
await orderApi.deleteOrder(order.id)
await this.loadOrders()
```

Do not mutate another role's list locally; reload from the server.

- [ ] **Step 5: Replace admin deletion with correction/audit UI**

Remove table selection, batch delete, and per-row delete from `admin/OrderManage.vue`. In the detail dialog load `AdminPaymentDetailDTO`, display immutable fields, bind only the five allowlisted fields, and show the returned audit list. Submit with `adminPaymentApi.adjust`, then reload detail and orders.

Do not restore payment-proof preview code. For historical records show the cleanup message instead.

- [ ] **Step 6: Run frontend tests and verify GREEN**

```powershell
npm.cmd --prefix frontend run test:unit
npm.cmd --prefix frontend run test:e2e -- payment-order.spec.js
```

Expected: PASS with role-local hiding and allowlisted administrator payloads.

- [ ] **Step 7: Commit order governance UI**

```powershell
git add frontend/src/api/index.js frontend/src/views/Orders.vue frontend/src/views/seller/OrderManage.vue frontend/src/views/admin/OrderManage.vue frontend/test/order-governance-client.test.mjs frontend/e2e/payment-order.spec.js
git commit -m "feat: add order visibility and payment audit UI"
```

## Task 8: Add scoped historical private-asset cleanup and rollback

**Files:**

- Create: `database/legacy_private_assets_cleanup_20260717.sql`
- Create: `database/legacy_private_assets_cleanup_20260717_rollback.sql`
- Create: `scripts/quarantine-legacy-private-assets.ps1`
- Create: `scripts/restore-quarantined-private-assets.ps1`
- Create: `deploy/scripts/quarantine-legacy-private-assets.sh`
- Create: `deploy/scripts/restore-quarantined-private-assets.sh`
- Create: `src/test/java/com/overseas/purchase/config/LegacyPrivateAssetCleanupScriptTest.java`
- Modify: `deploy/smoke-test.md`

- [ ] **Step 1: Write failing static safety tests**

Create a test that reads both SQL files and asserts the cleanup script contains all of:

```java
assertThat(sql).contains("KYC_PAYMENT_QR", "PAYMENT_PROOF", "START TRANSACTION", "cleanup_batch_id");
assertThat(sql).doesNotContain("DELETE FROM `upload_asset`");
assertThat(sql).doesNotContain("UPDATE `upload_asset` SET `deleted` = 1;");
assertThat(rollback).contains("relative_path", "kyc_files", "payment_proof", "qr_code_url");
```

Also assert both quarantine scripts require an explicit manifest and quarantine root and refuse a relative path containing `..`.

- [ ] **Step 2: Run the static test and verify RED**

```powershell
mvn -Dtest=LegacyPrivateAssetCleanupScriptTest test
```

Expected: FAIL because cleanup and rollback artifacts do not exist.

- [ ] **Step 3: Create scoped cleanup SQL**

The SQL must:

1. require a caller-supplied nonempty `@cleanup_batch_id`;
2. create a backup table keyed by batch and asset ID containing original asset metadata plus referenced `user.kyc_files`, `order.payment_proof`, and `payment_txn.qr_code_url`/`notify_raw` values;
3. populate candidates only from active `upload_asset` rows whose type is exactly `KYC_PAYMENT_QR` or `PAYMENT_PROOF`;
4. output precheck counts and candidate rows before mutation;
5. in one transaction, `JSON_REMOVE(..., '$.paymentQrAssetId')` only for valid matching KYC JSON, null matching payment-proof and legacy QR references, and set `upload_asset.deleted=1` only for IDs in that batch backup;
6. output postcheck counts and require a manual `COMMIT` choice documented at the top.

The rollback SQL restores only rows in the supplied batch and only when the current field is still empty/deleted, so it cannot overwrite later operator changes.

- [ ] **Step 4: Implement seven-day file quarantine scripts**

Both Windows and Linux scripts accept an exported UTF-8 CSV/TSV manifest with `asset_id,relative_path,sha256` and explicit upload/quarantine roots. The quarantine retention is exactly 7 天. For every row they must:

- resolve and verify the source remains inside `<upload-root>/private`;
- reject traversal and duplicate targets;
- verify SHA-256 before moving;
- create `<quarantine-root>/<batch-id>/manifest` with restrictive permissions where supported;
- move, never copy-and-delete silently;
- stop on the first mismatch and print only asset ID plus failure category.

Restore scripts reverse the move only if the destination is absent and the quarantined hash still matches. Permanent deletion is not part of either script; the smoke document records the separate human-approved purge after seven days.

- [ ] **Step 5: Run cleanup tests and local dry run**

```powershell
mvn -Dtest=LegacyPrivateAssetCleanupScriptTest test
powershell -ExecutionPolicy Bypass -File .\scripts\quarantine-legacy-private-assets.ps1 -Manifest .\target\legacy-assets-empty.csv -UploadRoot "$env:TEMP\legacy-post-p1-uploads" -QuarantineRoot "$env:TEMP\legacy-private-quarantine" -BatchId local-dry-run -WhatIf
```

Expected: test PASS; dry run reports zero or the exact candidate count without moving unrelated files.

- [ ] **Step 6: Commit cleanup and rollback artifacts**

```powershell
git add database/legacy_private_assets_cleanup_20260717.sql database/legacy_private_assets_cleanup_20260717_rollback.sql scripts/quarantine-legacy-private-assets.ps1 scripts/restore-quarantined-private-assets.ps1 deploy/scripts/quarantine-legacy-private-assets.sh deploy/scripts/restore-quarantined-private-assets.sh src/test/java/com/overseas/purchase/config/LegacyPrivateAssetCleanupScriptTest.java deploy/smoke-test.md
git commit -m "ops: add reversible legacy private asset quarantine"
```

## Task 9: Remove legacy configuration, harden logs, document, and verify

**Files:**

- Modify: `src/main/resources/application.yml`
- Modify: `deploy/.env.example`
- Modify: `deploy/docker-compose.yml`
- Modify: `deploy/README.md`
- Modify: `docs/云服务器部署指南.md`
- Modify: `docs/releases/production-preflight-template.md`
- Modify: `deploy/smoke-test.md`
- Modify: `src/test/java/com/overseas/purchase/config/ObservabilityConfigurationTest.java`
- Modify: `README.md` if it describes manual QR payment

- [ ] **Step 1: Write failing configuration/logging assertions**

Extend configuration tests to assert:

```java
assertThat(applicationYaml).contains("provider: ${PAYMENT_PROVIDER:ALIPAY}");
assertThat(applicationYaml).doesNotContain("payment-domain");
assertThat(compose).contains("PAYMENT_PROVIDER: ${PAYMENT_PROVIDER:-ALIPAY}");
assertThat(compose).doesNotContain("PAYMENT_DOMAIN");
assertThat(envExample).contains("PAYMENT_PROVIDER=ALIPAY");
assertThat(envExample).doesNotContain("PAYMENT_DOMAIN");
assertThat(applicationYaml).contains("com.alipay.api: OFF", "sdk.biz: OFF", "sdk.comm: OFF");
```

Add a repository scan assertion allowing `LEGACY_QR` only in the design/plan, history compatibility code/tests, cleanup SQL, and documentation that explicitly describes historical data. It must reject `LegacyQrPaymentProvider`, `PAYMENT_DOMAIN`, `payment.qrcode`, and a `LEGACY_QR` default/fallback in runtime/config files.

- [ ] **Step 2: Run configuration tests and verify RED**

```powershell
mvn -Dtest=ObservabilityConfigurationTest test
```

Expected: FAIL because runtime defaults, payment domain, and verbose Alipay SDK categories remain.

- [ ] **Step 3: Clean configuration and suppress sensitive SDK payload logs**

In `application.yml`, set the default Provider to ALIPAY, delete the `qrcode` block, and add:

```yaml
logging:
  level:
    org.springframework.web.client: WARN
    com.alipay.api: OFF
    sdk.biz: OFF
    sdk.comm: OFF
```

In `.env.example` and Compose, remove `PAYMENT_DOMAIN` and default `PAYMENT_PROVIDER` to `ALIPAY`. Keep all credential values empty. Do not add the local sandbox App ID or key paths used during manual verification.

- [ ] **Step 4: Update operational documentation**

Remove fixed-QR and payment-domain instructions. Add exact pre-deploy and post-deploy checks for:

- dynamic Alipay/WeChat prepay;
- missing-provider safe failure;
- no manual proof endpoints or controls;
- historical legacy rows display-only;
- buyer/seller independent hiding;
- administrator allowlist/audit;
- cleanup precheck, seven-day quarantine, restore, and approved purge.

Make clear that production cleanup is never run automatically and that private-file purge becomes irreversible after the seven-day gate.

- [ ] **Step 5: Run focused configuration tests and repository scans**

```powershell
mvn -Dtest=ObservabilityConfigurationTest,LegacyPrivateAssetCleanupScriptTest test
rg -n "PAYMENT_DOMAIN|LegacyQrPaymentProvider|payment\.qrcode" src deploy frontend README.md
rg -n "e\.getMessage\(\)" src/main/java
git diff --check
```

Expected: tests PASS; the first search has no runtime/config hits; any `e.getMessage()` hit is server-side logging/control flow only and never concatenated into a public `Result`.

- [ ] **Step 6: Stop local services before full verification**

Stop the currently running backend/frontend development processes gracefully. Leave the isolated MySQL 3307 data directory intact for Flyway and browser smoke verification.

- [ ] **Step 7: Run the complete automated suite**

```powershell
mvn test
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run test:unit
npm.cmd --prefix frontend run test:e2e
npm.cmd --prefix frontend run lint
npm.cmd --prefix frontend run build
docker compose -f deploy/docker-compose.yml --env-file deploy/.env.example config --quiet
git diff --check
```

Expected: all Maven tests pass with zero failures/errors; frontend unit/E2E/lint/build pass; Compose returns exit code 0; only documented existing bundle/audit warnings may remain and must be reported rather than hidden.

- [ ] **Step 8: Run disposable MySQL/Flyway verification**

Point `FLYWAY_IT_JDBC_URL` only at the isolated local MySQL 3307 disposable database created for this branch, then run:

```powershell
mvn -Dtest=FlywayMigrationTest test
```

Expected: V5 applies, second migrate executes zero migrations, and the test is not skipped. Do not use port 3306 or any production database.

- [ ] **Step 9: Run local dynamic-payment browser smoke**

Start backend with process-only environment variables for isolated MySQL 3307 and the existing local Alipay sandbox key files outside the repository. Start Vue on 8081. Verify:

1. demo buyer login succeeds;
2. a fresh pending order creates `channel=ALIPAY` and `WAIT_BUYER_PAY`;
3. the 320×320 data-URL QR renders;
4. no proof upload/manual confirm/fixed seller QR control appears;
5. buyer hide removes the row only from buyer view;
6. seller can still see it, then hide it independently;
7. administrator can still see it and can submit only an allowlisted correction with a visible audit entry;
8. repository status contains no secrets and no runtime-generated config.

Do not complete an actual charge unless the user explicitly requests it. Do not deploy or call production endpoints.

- [ ] **Step 10: Commit configuration and documentation**

```powershell
git add src/main/resources/application.yml deploy/.env.example deploy/docker-compose.yml deploy/README.md docs/云服务器部署指南.md docs/releases/production-preflight-template.md deploy/smoke-test.md src/test/java/com/overseas/purchase/config/ObservabilityConfigurationTest.java README.md
git commit -m "docs: finalize dynamic payment operations"
```

- [ ] **Step 11: Final review checkpoint**

Record exact test counts, frontend results, Compose result, local smoke evidence, cleanup dry-run candidate count, and all unverified production-only items. The release recommendation remains HOLD until the non-production/target-environment checks in the existing taskbook are completed; this local implementation does not authorize deployment.
