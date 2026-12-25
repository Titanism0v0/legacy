import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const testDir = path.dirname(fileURLToPath(import.meta.url))
const sourceDir = path.resolve(testDir, '../src')

function vueFiles(directory) {
  return readdirSync(directory, { withFileTypes: true }).flatMap((entry) => {
    const fullPath = path.join(directory, entry.name)
    if (entry.isDirectory()) return vueFiles(fullPath)
    return entry.isFile() && entry.name.endsWith('.vue') ? [fullPath] : []
  })
}

const forbiddenVisibleCopy = [
  'My Orders',
  'Pending Payment',
  'Fee Details',
  'Payment',
  'Refresh Status',
  'Order Detail',
  'Contact Seller',
  'Scan the QR code',
  'Failed to refresh payment status',
  'Community Exchange',
  'Publish',
  'Preview'
]

test('Vue user surfaces do not contain retired English UI copy', () => {
  const violations = []

  for (const file of vueFiles(sourceDir)) {
    const source = readFileSync(file, 'utf8')
    const template = source.match(/<template>[\s\S]*?<\/template>/)?.[0] || ''
    const textNodes = [...template.matchAll(/>([^<>]+)</g)]
      .map((match) => match[1].replace(/{{[\s\S]*?}}/g, ''))
      .join('\n')
    const literalAttributes = [...template.matchAll(/(?:title|label|placeholder|empty-text|alt)="([^"]+)"/g)]
      .map((match) => match[1])
      .join('\n')
    const messageCalls = [...source.matchAll(/\$(?:message\.(?:success|error|warning|info)|confirm|prompt)\([\s\S]{0,300}?\)/g)]
      .map((match) => match[0])
      .join('\n')
    const userVisibleSource = `${textNodes}\n${literalAttributes}\n${messageCalls}`

    for (const phrase of forbiddenVisibleCopy) {
      if (userVisibleSource.includes(phrase)) {
        violations.push(`${path.relative(sourceDir, file)}: ${phrase}`)
      }
    }
  }

  assert.deepEqual(violations, [])
})
