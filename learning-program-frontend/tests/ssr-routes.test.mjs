import assert from 'node:assert/strict'
import { readFileSync, statSync } from 'node:fs'
import { test } from 'node:test'
import { render } from '../dist/ssr/server/entry-server.js'

const client = new URL('../dist/ssr/client/', import.meta.url)
const manifest = JSON.parse(readFileSync(new URL('.vite/manifest.json', client), 'utf8'))

// 以页面文件名定位，允许迁移时改变目录。包含通知入口、消息链接和共学主线。
const routes = {
  '/index': 'HomePage.vue',
  '/notifications': 'NotificationPage.vue',
  '/groups/10': 'GroupDetailPage.vue',
  '/discussions/3': 'DiscussionDetailPage.vue',
  '/leaderboard': 'LeaderboardPage.vue',
  '/admin/notifications': 'AdminNotifications.vue',
}

for (const [url, page] of Object.entries(routes)) {
  test('SSR ' + url, async () => {
    const { html, modules } = await render(url)
    assert.ok(html.trim(), '渲染结果为空')
    const moduleId = modules.find(id => id.endsWith('/' + page))
    assert.ok(moduleId, '未渲染目标页面 ' + page)
    const entry = manifest[moduleId]
    assert.ok(entry?.css?.length, '客户端清单缺少页面样式 ' + moduleId)
    for (const file of [entry.file, ...entry.css]) {
      assert.ok(statSync(new URL(file, client)).size > 0, '空的构建产物 ' + file)
    }
  })
}
