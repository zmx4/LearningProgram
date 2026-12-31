import { createMemoryHistory, createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { currentRole, unauthorized } from '@/net'
import { groupRoutes } from '@/features/group'
import { rankingRoutes } from '@/features/ranking'
import { assessmentRoutes, adminAssessmentRoutes } from '@/features/assessment'
import { notificationRoute } from '@/features/notification'
import { adminCourseRoute, courseRoutes } from '@/features/course'
import { adminResourceRoute, resourceRoutes } from '@/features/resource'
import { discussionRoutes } from '@/features/discussion'
import { welcomeRoutes, profileRoute, settingsRoute, userRoute, adminUsersRoute } from '@/features/identity'
import { adminNotificationsRoute } from '@/features/admin'

// 首页开放给游客，其余主布局路由默认需要登录。子路由继承父级的访问限制。
function mainRoute(path: string, children: RouteRecordRaw[], requiresAuth = true): RouteRecordRaw {
    return { path, component: () => import('@/views/MainView.vue'), meta: { requiresAuth }, children }
}

const routes: RouteRecordRaw[] = [
    {
        path: '/',
        name: 'welcome',
        component: () => import('@/views/WelcomeView.vue'),
        children: welcomeRoutes,
    },
    mainRoute('/index', [{
        path: '',
        name: 'index',
        component: () => import('@/views/page/HomePage.vue'),
        meta: { title: '我的小组' },
    }], false),
    mainRoute('/notifications', [notificationRoute]),
    mainRoute('/tests', assessmentRoutes),
    mainRoute('/courses', courseRoutes),
    mainRoute('/resources', resourceRoutes),
    mainRoute('/discussions', discussionRoutes),
    mainRoute('/groups', groupRoutes),
    mainRoute('/leaderboard', rankingRoutes),
    mainRoute('/profile', [profileRoute]),
    mainRoute('/settings', [settingsRoute]),
    mainRoute('/user/:id', [userRoute]),
    {
        path: '/admin',
        name: 'admin',
        component: () => import('@/views/AdminView.vue'),
        redirect: { name: 'admin-users' },
        meta: { title: '管理员中心', requiresAuth: true, adminOnly: true },
        children: [
            adminUsersRoute,
            ...adminAssessmentRoutes,
            adminCourseRoute,
            adminResourceRoute,
            adminNotificationsRoute,
        ],
    },
]

/**
 * 以工厂方式创建路由实例：SSR 时每个请求都要一份独立路由（history 状态不能跨请求共享），
 * 客户端则始终只有一个实例。路由表与守卫逻辑对两者完全一致。
 */
function createAppRouter(history = import.meta.env.SSR ? createMemoryHistory() : createWebHistory(import.meta.env.BASE_URL)) {
    const router = createRouter({ history, routes })

    /**
     * 全局路由守卫：受保护路径未登录跳登录页；adminOnly 路由非 admin 拒绝；已登录用户访问 welcome 页跳首页。
     * SSR 下登录态只存在于浏览器 storage（服务端读不到），三类依赖登录态的跳转都无法判断，
     * 统一跳过：服务端按游客视角渲染目标页骨架，水合后客户端守卫会带着真实登录态重新纠正路由。
     */
    router.beforeEach((to) => {
        if (import.meta.env.SSR) {
            return true
        }

        const isUnauthenticated = unauthorized()

        if (isUnauthenticated && to.meta.requiresAuth) {
            return { name: 'welcome-login' }
        }

        if (to.meta.adminOnly && currentRole() !== 'admin') {
            return { name: 'index' }
        }

        if (typeof to.name === 'string' && to.name.startsWith('welcome') && !isUnauthenticated) {
            return { name: 'index' }
        }

        return true
    })

    // SPA 内导航同步页面标题；首次标题由 SSR 按 meta 生成（见 entry-server.ts）
    router.afterEach((to) => {
        if (typeof document === 'undefined') return
        const title = to.meta.title
        if (typeof title === 'string' && title) {
            document.title = `${title} - 学习平台`
        }
    })

    return router
}

export { createAppRouter }
