import assert from 'node:assert/strict'
import test from 'node:test'
import { mkdtemp, mkdir, rm, writeFile } from 'node:fs/promises'
import { randomBytes } from 'node:crypto'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { evaluateBundle } from '../scripts/check-bundle-budget.mjs'

test('bundle budget measures initial scripts and rejects incompressible oversize chunks', async () => {
  const root = await mkdtemp(join(tmpdir(), 'bundle-budget-'))
  try {
    await mkdir(join(root, 'js'))
    await writeFile(join(root, 'index.html'), '<script src="/js/app.js"></script>')
    await writeFile(join(root, 'js/app.js'), 'const ready = true;'.repeat(100))

    const budget = {
      maxInitialJsGzipKiB: 300,
      maxInitialJsTotalGzipKiB: 300,
      maxAsyncJsGzipKiB: 200
    }
    const result = await evaluateBundle(root, budget)
    assert.equal(result.initial.length, 1)
    assert.equal(result.violations.length, 0)

    await writeFile(join(root, 'js/app.js'), randomBytes(310 * 1024))
    const oversized = await evaluateBundle(root, budget)
    assert.match(oversized.violations.join('\n'), /initial chunk .* exceeds 300 KiB/)
  } finally {
    await rm(root, { recursive: true, force: true })
  }
})

test('bundle budget rejects a stable chunk that grows beyond its baseline allowance', async () => {
  const root = await mkdtemp(join(tmpdir(), 'bundle-growth-'))
  try {
    await mkdir(join(root, 'js'))
    await writeFile(join(root, 'index.html'), '<script src="/js/app.hash.js"></script>')
    await writeFile(join(root, 'js/app.hash.js'), randomBytes(12 * 1024))

    const result = await evaluateBundle(root, {
      maxInitialJsGzipKiB: 300,
      maxInitialJsTotalGzipKiB: 300,
      maxAsyncJsGzipKiB: 200,
      allowedGrowthPercent: 10,
      baselineInitialJsTotalGzipKiB: 10,
      baselineChunksGzipKiB: { 'js/app.': 10 }
    })

    assert.match(result.violations.join('\n'), /grew beyond the 10% allowance/)
  } finally {
    await rm(root, { recursive: true, force: true })
  }
})
