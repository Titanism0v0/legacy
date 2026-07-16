const { expect } = require('@playwright/test')

const pngFixture = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=',
  'base64'
)
const jpegFixture = Buffer.from('/9j/4AAQSkZJRgABAQAAAQABAAD/2Q==', 'base64')

function jsonEnvelope(data) {
  return { code: 200, message: 'success', data }
}

async function installSession(page, user, token = 'e2e-browser-token') {
  await page.addInitScript(({ sessionUser, sessionToken }) => {
    sessionStorage.setItem('user', JSON.stringify(sessionUser))
    sessionStorage.setItem('token', sessionToken)
  }, { sessionUser: user, sessionToken: token })
}

function observePage(page) {
  const consoleErrors = []
  const failedRequests = []
  page.on('console', message => {
    if (message.type() === 'error') consoleErrors.push(message.text())
  })
  page.on('requestfailed', request => {
    failedRequests.push(`${request.method()} ${request.url()}: ${request.failure()?.errorText || 'failed'}`)
  })
  return () => {
    expect(consoleErrors, `unexpected console errors:\n${consoleErrors.join('\n')}`).toEqual([])
    expect(failedRequests, `unexpected failed requests:\n${failedRequests.join('\n')}`).toEqual([])
  }
}

async function installApiMocks(page, handlers = {}) {
  await page.addInitScript(() => {
    if (window.__e2eWebSocketInstalled) return
    window.__e2eWebSocketInstalled = true
    window.__e2eWebSocketUrls = []
    class MockWebSocket {
      static CONNECTING = 0
      static OPEN = 1
      static CLOSED = 3
      constructor(url) {
        this.url = url
        this.readyState = MockWebSocket.CONNECTING
        window.__e2eWebSocketUrls.push(url)
        setTimeout(() => {
          this.readyState = MockWebSocket.OPEN
          if (this.onopen) this.onopen()
        }, 0)
      }
      send() {}
      close() {
        this.readyState = MockWebSocket.CLOSED
        if (this.onclose) this.onclose()
      }
    }
    window.WebSocket = MockWebSocket
  })
  await page.route('**/api/**', async route => {
    const request = route.request()
    const url = new URL(request.url())
    const key = `${request.method()} ${url.pathname}`
    const handler = handlers[key] || handlers[url.pathname]
    if (handler) {
      await handler(route, request, url)
      return
    }

    let data = {}
    if (url.pathname === '/api/exchange-rate/current') {
      data = { rates: { CNY: 1 }, source: 'E2E_FIXTURE', fallbackApplied: false }
    } else if (url.pathname.startsWith('/api/category/')) {
      data = []
    } else if (url.pathname === '/api/product/list') {
      data = { current: 1, size: 10, total: 0, records: [] }
    } else if (url.pathname === '/api/chat/sessions' || url.pathname === '/api/chat/messages') {
      data = { current: 1, size: 100, total: 0, records: [] }
    } else if (url.pathname === '/api/order/list') {
      data = []
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(jsonEnvelope(data)) })
  })
}

async function fulfillJson(route, data, status = 200) {
  await route.fulfill({
    status,
    contentType: 'application/json',
    body: JSON.stringify(status === 200 ? jsonEnvelope(data) : { code: status, message: 'denied' })
  })
}

module.exports = {
  fulfillJson,
  installApiMocks,
  installSession,
  jpegFixture,
  observePage,
  pngFixture
}
