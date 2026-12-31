import assert from 'node:assert/strict'
import { readFileSync, readdirSync } from 'node:fs'
import { dirname, join, relative, resolve, sep } from 'node:path'
import { test } from 'node:test'
import { fileURLToPath } from 'node:url'
import ts from 'typescript'
import { parse } from 'vue/compiler-sfc'

const src = fileURLToPath(new URL('../src/', import.meta.url))
const features = join(src, 'features')

function scripts(path) {
  const source = readFileSync(path, 'utf8')
  if (!path.endsWith('.vue')) return source
  const { descriptor } = parse(source, { filename: path })
  return [descriptor.script?.content, descriptor.scriptSetup?.content].join('\n')
}

test('跨模块的静态导入、重导出和动态导入只使用 features 的公开入口', () => {
  const violations = []
  for (const file of readdirSync(src, { recursive: true })) {
    if (!/\.(ts|vue)$/.test(file)) continue
    const path = join(src, file)
    const owner = relative(features, path).split(sep)[0]
    for (const { fileName } of ts.preProcessFile(scripts(path), true, true).importedFiles) {
      if (!fileName.startsWith('@/') && !fileName.startsWith('.')) continue
      const target = fileName.startsWith('@/')
        ? resolve(src, fileName.slice(2))
        : resolve(dirname(path), fileName)
      const [feature, ...parts] = relative(features, target).split(sep)
      if (owner === 'group' && feature === 'ranking') {
        violations.push(file + ' -> ' + fileName + ' (排行只能单向依赖小组)')
        continue
      }
      if (feature === '..' || owner === feature || !parts.length) continue
      if (parts.length === 1 && /^index(\.ts)?$/.test(parts[0])) continue
      violations.push(file + ' -> ' + fileName)
    }
  }
  assert.deepEqual(violations, [])
})

test('业务模块的请求路径集中在各自的 api.ts', () => {
  const violations = []
  for (const feature of readdirSync(features)) {
    const root = join(features, feature)
    for (const file of readdirSync(root, { recursive: true })) {
      if (file === 'api.ts' || !file.endsWith('.ts') && !file.endsWith('.vue')) continue
      const path = join(root, file)
      if (scripts(path).includes('/api/')) violations.push(relative(src, path))
    }
  }
  assert.deepEqual(violations, [])
})
