import assert from 'node:assert/strict'
import test from 'node:test'
import { readFile } from 'node:fs/promises'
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
