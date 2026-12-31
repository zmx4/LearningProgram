export interface GroupSummary {
  id: number
  name: string
  ownerId: number
  ownerName: string
  inviteCode: string
  memberCount: number
  role: string
  publicVisible: boolean
  joinApproval: boolean
  createdAt: string
  ongoingTasks?: number
  overdueTasks?: number
  completedTasks?: number
}

export interface PublicGroup {
  id: number
  name: string
  ownerId: number
  ownerName: string
  memberCount: number
  joinApproval: boolean
  createdAt: string
  joined: boolean
  pending: boolean
}

export interface GroupJoinResult {
  status: 'joined' | 'pending'
  group: GroupSummary
}

export interface GroupJoinRequest {
  id: number
  accountId: number
  username: string | null
  avatar?: string | null
  createdAt: string
}

export interface GroupMember {
  accountId: number
  username: string
  role: string
  joinedAt: string
  avatar?: string | null
}

export interface GroupDetail {
  group: GroupSummary
  members: GroupMember[]
}

export interface GroupMessage {
  id: number
  accountId: number
  username: string
  role: string
  type: string
  title: string | null
  content: string
  createdAt: string
  avatar?: string | null
}

export type TaskItemType = 'course' | 'resource' | 'member_visit' | 'text' | 'word_test' | 'question_set'

export interface TaskItem {
  id: number
  type: TaskItemType
  refId: number | null
  source?: string | null
  passScore?: number | null
  title: string
  myCompleted: boolean | null
  myCompletedAt: string | null
  completedCount: number | null
}

export interface GroupTask {
  id: number
  title: string
  content: string
  accountId: number
  username: string
  createdAt: string
  dueAt?: string | null
  myFinished?: boolean
  myFinishedAt?: string | null
  lateCompleted?: boolean
  items: TaskItem[]
  memberCount: number
  myCompleted: number
  totalItems: number
  totalCompletions: number
  progressPercent: number | null
}

export interface TaskProgressMatrix {
  taskId: number
  title: string
  items: TaskItem[]
  members: {
    accountId: number
    username: string
    role: string
    completedItems: number
    totalItems: number
    percent: number | null
    itemStatuses: { itemId: number; completed: boolean; completedAt: string | null }[]
  }[]
}

export interface NamedOption {
  id: number
  title: string
}

export interface TaskItemDraft {
  type: TaskItemType
  refId: number | null
  title: string
  source?: string | null
  passScore?: number | null
}
export interface TodoItem {
  key: string
  groupId: number
  groupName: string
  taskId: number
  taskTitle: string
  itemTitle: string
  dueAt: string | null
}

export interface GroupOverview {
  groups: GroupSummary[]
  todos: TodoItem[]
  totalOngoing: number
  totalOverdue: number
  totalCompleted: number
}

export interface MemberTaskStatus {
  taskId: number
  title: string
  createdAt: string
  completedItems: number
  totalItems: number
  percent: number | null
  items: TaskItem[]
}

export interface MemberDetail {
  accountId: number
  username: string
  email: string
  bio: string
  role: string
  joinedAt: string
  avatar?: string | null
  tasks: MemberTaskStatus[]
}

export interface GroupSettings {
  publicVisible: boolean
  joinApproval: boolean
}

export interface TaskPayload {
  title: string
  content: string
  dueAt: string | null
  items: TaskItemDraft[]
}
