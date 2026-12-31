import type { RouteRecordRaw } from 'vue-router'

export { default as GroupActions } from './components/GroupActions.vue'
export { fetchMyGroups, fetchGroupOverview } from './api'
export type { GroupOverview, GroupSummary, TodoItem } from './types'

export const groupRoutes: RouteRecordRaw[] = [
  {
    path: '',
    name: 'groups',
    component: () => import('./pages/GroupsPage.vue'),
    meta: { title: '学习小组' },
  },
  {
    path: ':id',
    name: 'group-detail',
    component: () => import('./pages/GroupDetailPage.vue'),
    meta: { title: '小组聊天', hideTopbar: true },
  },
  {
    path: ':id/members/:memberId',
    name: 'group-member-detail',
    component: () => import('./pages/GroupMemberDetailPage.vue'),
    meta: { title: '成员详情' },
  },
]
