export interface NotificationDraft {
  title: string
  content: string
}

export interface NotificationRequest extends NotificationDraft {
  type: string
  targetType: string
  targetRole: string
  userIds: number[]
}
