import type { RouteRecordRaw } from 'vue-router'

export const adminNotificationsRoute: RouteRecordRaw = {
  path: 'notifications',
  name: 'admin-notifications',
  component: () => import('./pages/AdminNotifications.vue'),
  meta: { title: '通知管理' },
}
