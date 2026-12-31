export { useNotificationBadge } from './composables/useNotificationBadge'

export const notificationRoute = {
  path: '',
  name: 'notifications',
  component: () => import('./pages/NotificationPage.vue'),
}
