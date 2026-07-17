import assert from 'node:assert/strict'
import test from 'node:test'
import { readFile, readdir } from 'node:fs/promises'
import vm from 'node:vm'

async function loadResponseSuccessHandler() {
  const source = await readFile(new URL('../src/utils/axios.js', import.meta.url), 'utf8')
  let responseSuccessHandler
  const axios = {
    create() {
      return {
        interceptors: {
          request: { use() {} },
          response: {
            use(onFulfilled) {
              responseSuccessHandler = onFulfilled
            }
          }
        }
      }
    }
  }
  const executable = source
    .replace(/^import .*$/gm, '')
    .replace('export default service', '')
  vm.runInNewContext(executable, {
    axios,
    Message: { error() {} },
    store: { state: {}, dispatch() {} },
    window: undefined
  })
  return responseSuccessHandler
}

test('blob response bypasses JSON result-envelope handling', async () => {
  const onFulfilled = await loadResponseSuccessHandler()
  const response = { config: { responseType: 'blob' }, data: { binary: true } }
  let resolved
  let rejected
  try {
    resolved = await Promise.resolve(onFulfilled(response))
  } catch (error) {
    rejected = error
  }

  assert.equal(rejected, undefined)
  assert.equal(resolved, response)
})

test('private image uploads preserve the browser-selected file name and type', async () => {
  const files = [
    '../src/views/Payment.vue',
    '../src/views/Orders.vue',
    '../src/views/UserProfile.vue'
  ]
  for (const file of files) {
    const source = await readFile(new URL(file, import.meta.url), 'utf8')
    assert.doesNotMatch(source, /formData\.append\('file', raw,\s*`[^`]*\.(?:jpg|jpeg|png|gif)`\)/i)
  }
})

async function loadVueComponentOptions(relativePath, overrides = {}) {
  const source = await readFile(new URL(relativePath, import.meta.url), 'utf8')
  const script = source.match(/<script>([\s\S]*?)<\/script>/)
  assert.ok(script, `${relativePath} must contain a script block`)

  const executable = script[1]
    .replace(/^import .*$/gm, '')
    .replace('export default {', 'componentOptions = {')
  const sandbox = {
    componentOptions: undefined,
    currencies: [],
    connect() {},
    onMessage() {},
    offMessage() {},
    disconnect() {},
    ...overrides
  }
  vm.runInNewContext(executable, sandbox)
  return sandbox.componentOptions
}

test('avatar rendering accepts a null display name', async () => {
  const component = await loadVueComponentOptions('../src/components/Avatar.vue')
  const context = { name: null, backgroundColor: '' }

  assert.equal(component.computed.initials.call(context), 'U')
  assert.equal(component.computed.generatedBackgroundColor.call(context), '#3375E0')
})

test('main layout reads currency from the global mixin without redefining it in data', async () => {
  const source = await readFile(new URL('../src/layouts/MainLayout.vue', import.meta.url), 'utf8')

  assert.match(source, /:value="currentCurrency"/)
  assert.doesNotMatch(source, /v-model="currentCurrency"/)
  assert.doesNotMatch(source, /currentCurrency:\s*this\.\$store\.state\.currency/)
})

test('retired fixed QR and payment proof controls are absent while dynamic polling remains', async () => {
  const sources = {}
  for (const [name, path] of Object.entries({
    orders: '../src/views/Orders.vue',
    payment: '../src/views/Payment.vue',
    profile: '../src/views/UserProfile.vue',
    adminUsers: '../src/views/admin/UserManage.vue',
    adminOrders: '../src/views/admin/OrderManage.vue',
    api: '../src/api/index.js'
  })) {
    sources[name] = await readFile(new URL(path, import.meta.url), 'utf8')
  }

  assert.doesNotMatch(sources.orders, /payment-proof|requiresPaymentProof|sellerPaymentQrAssetId|paymentProofAssetId/)
  assert.doesNotMatch(sources.payment, /payment-proof|requiresPaymentProof|confirmPayment|paymentProofAssetId/)
  assert.doesNotMatch(sources.profile, /KYC_PAYMENT_QR|paymentQrAssetId|收款码/)
  assert.doesNotMatch(sources.adminUsers, /paymentQrPreviewUrl|paymentQrAssetId|查看收款码/)
  assert.doesNotMatch(sources.adminOrders, /paymentProofPreviewUrl|previewPaymentProof|查看付款凭证/)
  assert.doesNotMatch(sources.api, /confirmPayment|batchDeleteOrders/)
  assert.match(sources.orders, /qrCodeImage/)
  assert.match(sources.orders, /startPaymentPolling/)
})

test('release backup verifies its manifest from the backup directory', async () => {
  const source = await readFile(
    new URL('../../deploy/scripts/create-release-backup.sh', import.meta.url),
    'utf8'
  )

  assert.match(source, /\(cd "\$backup_root" && sha256sum -c manifest\.sha256\)/)
  assert.doesNotMatch(source, /^sha256sum -c "\$backup_root\/manifest\.sha256"$/m)
})

test('release backup enforces private permissions and verifies an optional mirror copy', async () => {
  const source = await readFile(
    new URL('../../deploy/scripts/create-release-backup.sh', import.meta.url),
    'utf8'
  )

  assert.match(source, /^umask 077$/m)
  assert.match(source, /assert_private_permissions/)
  assert.match(source, /BACKUP_MIRROR_DIR/)
  assert.match(source, /mirror_staging/)
  assert.match(source, /sha256sum -c manifest\.sha256/)
  assert.match(source, /trap cleanup_on_failure ERR INT TERM/)
})

test('production deployment is serialized and protected by an environment', async () => {
  const source = await readFile(
    new URL('../../.github/workflows/auto-deploy.yml', import.meta.url),
    'utf8'
  )

  assert.match(source, /group: auto-deploy-main\s+cancel-in-progress: false/)
  assert.match(source, /build-release:[\s\S]*?runs-on: ubuntu-latest/)
  assert.match(source, /deploy-production:[\s\S]*?needs: build-release/)
  assert.match(source, /environment:\s+name: production/)
  assert.match(source, /Deploy summary: commit=%s release=%s target=%s backup=%s/)
})

test('production source and payment docs do not expose debug output or a public QR asset', async () => {
  async function collectSources(directory) {
    const entries = await readdir(directory, { withFileTypes: true })
    const sources = []
    for (const entry of entries) {
      const path = new URL(`${entry.name}${entry.isDirectory() ? '/' : ''}`, directory)
      if (entry.isDirectory()) {
        sources.push(...await collectSources(path))
      } else if (/\.(?:js|vue)$/.test(entry.name)) {
        sources.push(path)
      }
    }
    return sources
  }

  const sourceFiles = await collectSources(new URL('../src/', import.meta.url))
  for (const file of sourceFiles) {
    const source = await readFile(file, 'utf8')
    assert.doesNotMatch(source, /\bconsole\.(?:log|warn|error|debug|info)\s*\(/, file.pathname)
  }

  const eslintConfig = await readFile(new URL('../.eslintrc.cjs', import.meta.url), 'utf8')
  assert.match(eslintConfig, /'no-console':\s*process\.env\.NODE_ENV === 'production' \? 'error'/)
  await assert.rejects(readFile(new URL('../../src/main/resources/static/qrcode.png', import.meta.url)))

  for (const doc of ['../../docs/修复说明.md', '../../docs/收款码使用说明.md']) {
    const content = await readFile(new URL(doc, import.meta.url), 'utf8')
    assert.doesNotMatch(content, /(?:static|public)\/qrcode\.png|qrcode-image-path/)
    assert.match(content, /\/api\/private-file\/\{assetId\}/)
  }
})
