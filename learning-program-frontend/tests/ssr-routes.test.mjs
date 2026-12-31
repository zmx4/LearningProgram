import assert from 'node:assert/strict'
import { readFileSync, statSync } from 'node:fs'
import { test } from 'node:test'
import { render } from '../dist/ssr/server/entry-server.js'

const client = new URL('../dist/ssr/client/', import.meta.url)
const manifest = JSON.parse(readFileSync(new URL('.vite/manifest.json', client), 'utf8'))

// 以页面文件名定位，允许迁移时改变目录。包含通知入口、消息链接和共学主线。
const routes = {
  '/': 'LoginPage.vue',
  '/register': 'RegisterPage.vue',
  '/forget': 'ForgetPage.vue',
  '/index': 'HomePage.vue',
  '/profile': 'ProfilePage.vue',
  '/settings': 'SettingsPage.vue',
  '/user/7': 'UserPage.vue',
  '/courses': 'CoursesPage.vue',
  '/courses/1': 'CourseStudyPage.vue',
  '/resources': 'ResourcesPage.vue',
  '/discussions': 'DiscussionPage.vue',
  '/notifications': 'NotificationPage.vue',
  '/groups': 'GroupsPage.vue',
  '/groups/10': 'GroupDetailPage.vue',
  '/groups/10/members/7': 'GroupMemberDetailPage.vue',
  '/tests': 'TestsPage.vue',
  '/tests/words?source=cet4': 'WordTestPage.vue',
  '/tests/knowledge?set=3': 'KnowledgeTestPage.vue',
  '/admin/questions': 'AdminQuestions.vue',
  '/admin': 'AdminUsers.vue',
  '/admin/users': 'AdminUsers.vue',
  '/admin/resources': 'AdminResources.vue',
  '/admin/sets': 'AdminQuestionSets.vue',
  '/admin/courses': 'AdminCourses.vue',
  '/discussions/3': 'DiscussionDetailPage.vue',
  '/leaderboard': 'LeaderboardPage.vue',
  '/leaderboard?groupId=10': 'LeaderboardPage.vue',
  '/admin/notifications': 'AdminNotifications.vue',
}

for (const [url, page] of Object.entries(routes)) {
  test('SSR ' + url, async () => {
    const { html, modules } = await render(url)
    assert.ok(html.trim(), '渲染结果为空')
    const moduleId = modules.find(id => id.endsWith('/' + page))
    assert.ok(moduleId, '未渲染目标页面 ' + page)
    const entry = manifest[moduleId]
    assert.ok(entry?.file, '客户端清单缺少页面脚本 ' + moduleId)
    // 没有独立样式的页面检查所在布局的样式产物。
    const layout = { 'AdminQuestionSets.vue': 'AdminView.vue', 'ForgetPage.vue': 'WelcomeView.vue' }[page]
    const styleOwner = layout ? modules.find(id => id.endsWith('/' + layout)) : moduleId
    const styles = manifest[styleOwner]?.css
    assert.ok(styles?.length, '客户端清单缺少页面或布局样式 ' + moduleId)
    for (const file of [entry.file, ...styles]) {
      assert.ok(statSync(new URL(file, client)).size > 0, '空的构建产物 ' + file)
    }
  })
}
