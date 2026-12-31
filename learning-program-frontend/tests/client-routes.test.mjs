import assert from 'node:assert/strict'
import { after, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { build } from 'vite'
import { createMemoryHistory } from 'vue-router'

// 编译客户端分支，使用真实路由表和导航守卫。仅替换浏览器历史、会话和页面组件。
const src = fileURLToPath(new URL('../src', import.meta.url))
const [{ output }] = await build({
  configFile: false,
  logLevel: 'error',
  resolve: { alias: { '@': src } },
  plugins: [{
    name: 'router-fixtures',
    enforce: 'pre',
    load(id) {
      if (id.endsWith('.vue')) return 'export default { render: () => null }'
      if (id.endsWith('/net/index.ts')) return `
        export const unauthorized = () => !globalThis.testRole
        export const currentRole = () => globalThis.testRole
        export let get, post, del, put, publicGet, publicPost
      `
    },
  }],
  build: {
    write: false,
    lib: { entry: src + '/router/index.ts', formats: ['es'] },
    rolldownOptions: { output: { codeSplitting: false } },
  },
})
const { createAppRouter } = await import('data:text/javascript;base64,' + Buffer.from(output[0].code).toString('base64'))
after(() => { delete globalThis.testRole })

async function navigate(role, url) {
  globalThis.testRole = role
  const router = createAppRouter(createMemoryHistory())
  await router.push(url)
  return router.currentRoute.value
}

test('游客可访问首页和认证页面，业务页面跳转登录', async () => {
  for (const url of ['/', '/register', '/forget', '/index']) {
    assert.equal((await navigate(null, url)).path, url)
  }
  for (const url of ['/admin', '/profile', '/settings', '/user/7', '/tests/words', '/groups/10',
    '/leaderboard', '/notifications', '/courses', '/resources', '/discussions']) {
    assert.equal((await navigate(null, url)).name, 'welcome-login', url)
  }
})

test('后台所有子页面继承管理员限制，管理员入口重定向至用户管理', async () => {
  const routes = createAppRouter(createMemoryHistory()).getRoutes().filter(route => route.name?.startsWith('admin-'))
  assert.equal(routes.length, 6)
  for (const route of routes) {
    assert.equal((await navigate('user', route.path)).name, 'index', route.path)
    assert.equal((await navigate('admin', route.path)).name, route.name)
  }
  assert.equal((await navigate('admin', '/admin')).name, 'admin-users')
  assert.equal((await navigate('user', '/register')).name, 'index')
  assert.equal((await navigate('user', '/groups/10')).meta.hideTopbar, true)
})
