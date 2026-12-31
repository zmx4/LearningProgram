import type { RouteRecordRaw } from 'vue-router'

export { fetchAdminUsers, fetchProfile } from './api'
export type { AdminUser } from './types'

export const welcomeRoutes: RouteRecordRaw[] = [
  { path: '', name: 'welcome-login', component: () => import('./pages/LoginPage.vue') },
  { path: 'register', name: 'welcome-register', component: () => import('./pages/RegisterPage.vue') },
  { path: 'forget', name: 'welcome-forget', component: () => import('./pages/ForgetPage.vue') },
]

export const profileRoute: RouteRecordRaw = {
  path: '',
  name: 'profile',
  component: () => import('./pages/ProfilePage.vue'),
  meta: { title: '个人信息' },
}

export const settingsRoute: RouteRecordRaw = {
  path: '',
  name: 'settings',
  component: () => import('./pages/SettingsPage.vue'),
  meta: { title: '设置' },
}

export const userRoute: RouteRecordRaw = {
  path: '',
  name: 'user',
  component: () => import('./pages/UserPage.vue'),
  meta: { title: '用户信息' },
}

export const adminUsersRoute: RouteRecordRaw = {
  path: 'users',
  name: 'admin-users',
  component: () => import('./pages/AdminUsers.vue'),
  meta: { title: '用户管理' },
}
