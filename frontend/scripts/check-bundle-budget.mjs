import { readFile, readdir } from 'node:fs/promises'
import { gzipSync } from 'node:zlib'
import { join, relative, sep } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

function kib(bytes) {
  return Math.round((bytes / 1024) * 100) / 100
}

async function listJavaScript(directory) {
  const entries = await readdir(directory, { withFileTypes: true })
  const files = []
  for (const entry of entries) {
    const path = join(directory, entry.name)
    if (entry.isDirectory()) files.push(...await listJavaScript(path))
    else if (entry.name.endsWith('.js')) files.push(path)
  }
  return files
}

function scriptPaths(indexHtml) {
  const paths = new Set()
  const pattern = /<script[^>]+src=["']([^"']+\.js(?:\?[^"']*)?)["']/g
  let match
  while ((match = pattern.exec(indexHtml)) !== null) {
    const clean = match[1].split('?')[0].replace(/^https?:\/\/[^/]+/, '').replace(/^\//, '')
    paths.add(clean.replaceAll('/', sep))
  }
  return paths
}

export async function evaluateBundle(distDirectory, budget) {
  const indexHtml = await readFile(join(distDirectory, 'index.html'), 'utf8')
  const initialPaths = scriptPaths(indexHtml)
  const files = await listJavaScript(join(distDirectory, 'js'))
  const chunks = []

  for (const file of files) {
    const content = await readFile(file)
    const path = relative(distDirectory, file)
    chunks.push({
      path: path.replaceAll(sep, '/'),
      rawKiB: kib(content.length),
      gzipKiB: kib(gzipSync(content, { level: 9 }).length),
      initial: initialPaths.has(path)
    })
  }

  const initial = chunks.filter(chunk => chunk.initial)
  const asyncChunks = chunks.filter(chunk => !chunk.initial)
  const violations = []
  const initialTotal = Math.round(initial.reduce((sum, chunk) => sum + chunk.gzipKiB, 0) * 100) / 100

  if (initial.length === 0) violations.push('no initial JavaScript was found in dist/index.html')
  for (const chunk of initial) {
    if (chunk.gzipKiB > budget.maxInitialJsGzipKiB) {
      violations.push(`initial chunk ${chunk.path} is ${chunk.gzipKiB} KiB and exceeds ${budget.maxInitialJsGzipKiB} KiB`)
    }
  }
  if (initialTotal > budget.maxInitialJsTotalGzipKiB) {
    violations.push(`initial JavaScript total is ${initialTotal} KiB and exceeds ${budget.maxInitialJsTotalGzipKiB} KiB`)
  }
  for (const chunk of asyncChunks) {
    if (chunk.gzipKiB > budget.maxAsyncJsGzipKiB) {
      violations.push(`async chunk ${chunk.path} is ${chunk.gzipKiB} KiB and exceeds ${budget.maxAsyncJsGzipKiB} KiB`)
    }
  }

  const growthMultiplier = 1 + ((budget.allowedGrowthPercent || 0) / 100)
  if (budget.baselineInitialJsTotalGzipKiB) {
    const allowedInitialTotal = Math.round(budget.baselineInitialJsTotalGzipKiB * growthMultiplier * 100) / 100
    if (initialTotal > allowedInitialTotal) {
      violations.push(`initial JavaScript total grew beyond the ${budget.allowedGrowthPercent}% allowance: ${initialTotal} KiB > ${allowedInitialTotal} KiB`)
    }
  }
  for (const [prefix, baselineGzipKiB] of Object.entries(budget.baselineChunksGzipKiB || {})) {
    const chunk = chunks.find(candidate => candidate.path.startsWith(prefix))
    if (!chunk) continue
    const allowedGzipKiB = Math.round(baselineGzipKiB * growthMultiplier * 100) / 100
    if (chunk.gzipKiB > allowedGzipKiB) {
      violations.push(`${chunk.path} grew beyond the ${budget.allowedGrowthPercent}% allowance: ${chunk.gzipKiB} KiB > ${allowedGzipKiB} KiB`)
    }
  }

  return { initial, asyncChunks, initialTotalGzipKiB: initialTotal, violations }
}

async function main() {
  const scriptDirectory = fileURLToPath(new URL('.', import.meta.url))
  const frontendDirectory = join(scriptDirectory, '..')
  const budget = JSON.parse(await readFile(join(frontendDirectory, 'bundle-budget.json'), 'utf8'))
  const result = await evaluateBundle(join(frontendDirectory, 'dist'), budget)

  process.stdout.write(`${JSON.stringify(result, null, 2)}\n`)
  if (result.violations.length > 0) process.exitCode = 1
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  await main()
}
