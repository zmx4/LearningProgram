import { post } from '@/net'
import type { NotificationDraft, NotificationRequest } from './types'

export function draftNotification(payload: { purpose: string; audience: string },
                                  success: (data: NotificationDraft) => void,
                                  failure: (message: string, status?: number) => void,
                                  error: (error: unknown) => void) {
  post<NotificationDraft>('/api/admin/ai/notifications/draft', payload, success, failure, error)
}

export function broadcastNotification(payload: NotificationRequest, success: (data: { sentCount: number }) => void,
                                      failure: () => void) {
  post<{ sentCount: number }>('/api/admin/notifications', payload, success, failure)
}
