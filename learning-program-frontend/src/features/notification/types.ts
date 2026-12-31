export interface NotificationItem {
  id: number
  accountId: number
  title: string
  content: string
  link: string | null
  type: string
  read: boolean
  createdAt: string
}

export interface NotificationResponse {
  items: NotificationItem[]
  unreadCount: number
}

export interface UnreadCountResponse {
  count: number
}
