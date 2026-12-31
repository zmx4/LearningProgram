import { get, post } from '@/net'
import type { NotificationResponse, UnreadCountResponse } from './types'

const base = '/api/notifications'

export function fetchNotifications(success: (data: NotificationResponse) => void, failure: () => void) {
  get<NotificationResponse>(base, success, failure)
}

export function fetchUnreadCount(success: (data: UnreadCountResponse) => void) {
  get<UnreadCountResponse>(base + '/unread-count', success, () => undefined)
}

export function markNotificationRead(id: number, success: () => void) {
  post<void>(base + '/' + id + '/read', null, success)
}

export function markAllNotificationsRead(success: () => void) {
  post<void>(base + '/read-all', null, success)
}
